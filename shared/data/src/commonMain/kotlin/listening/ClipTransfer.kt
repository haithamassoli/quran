package com.haithamassoli.aywabayan.data.listening

import com.haithamassoli.aywabayan.data.network.UnansweredException
import com.haithamassoli.aywabayan.data.network.failWhenRefused
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okio.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Fetches the file of one ayah. One that takes longer than [headStart] is given to [onArriving], to be heard while the
 * rest comes. A file that is here sooner, or whose length the host does not say, is only returned.
 *
 * A listener without a connection hears so after [ATTEMPTS] attempts. Once some of the ayah is here there is something to
 * go on from: it is given up when nothing more came for [patience], and never before another attempt, as a connection
 * that fell silent is only noticed after a while. It waits less, [SILENT_PATIENCE], as long as nothing of it
 * [is heard][ArrivingAudio.isHeard].
 */
internal class ClipTransfer(
    private val http: HttpClient,
    private val url: String,
    private val onArriving: (suspend (ArrivingAudio) -> Unit)?,
    private val patience: Duration = PATIENCE,
    private val headStart: Duration = HEAD_START,
    private val clock: TimeSource = TimeSource.Monotonic,
) {
    private val arriving = MutableStateFlow<ArrivingAudio?>(null)
    private val audio get() = arriving.value

    /** What the host calls the version of the file that [audio] holds the start of, to ask for the rest of no other. */
    private var version: String? = null

    /** When the last new byte came. */
    private var progress = clock.markNow()

    /**
     * The whole file.
     *
     * @throws UnansweredException when another attempt may bring it later.
     */
    suspend fun fetch(): ByteArray =
        coroutineScope {
            val offer = onArriving?.let { launch { offer(it) } }
            try {
                untilWhole()
            } finally {
                offer?.cancel()
                // Also when the listener went on to another ayah: nobody waits for what will not come.
                audio?.takeUnless { it.whole }?.fail()
            }
        }

    private suspend fun untilWhole(): ByteArray {
        var failures = 0
        while (true) {
            val before = arrived()
            val wait: Duration
            try {
                return http.prepareGet(url) { askForRest() }.execute(::receive)
            } catch (
                // OkHttp and Darwin have different transport exceptions.
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                currentCoroutineContext().ensureActive()
                if (e is CancellationException || e is RefusedAudioException) throw e
                val failure = e as? UnansweredException ?: UnansweredException("No whole answer", e)
                failures = if (arrived() > before) 1 else failures + 1
                val limit = if (audio?.isHeard == true) patience else SILENT_PATIENCE
                val hopeless =
                    if (arrived() == 0) failures >= ATTEMPTS else failures > 1 && progress.elapsedNow() > limit
                // A server that wants to be left alone for longer is not asked before: a download waits for it.
                if (hopeless || failure.wait > limit) throw failure
                wait = failure.wait
            }
            delay(maxOf(PAUSE * failures.coerceAtMost(LONGEST_PAUSE), wait))
        }
    }

    private fun arrived() = audio?.arrival?.value?.bytes ?: 0

    private fun HttpRequestBuilder.askForRest() {
        // The file is compressed already; a second layer would make its length and ranges meaningless.
        header(HttpHeaders.AcceptEncoding, "identity")
        val known = version
        if (known != null && arrived() > 0) {
            header(HttpHeaders.Range, "bytes=${arrived()}-")
            header(HttpHeaders.IfRange, known)
        }
    }

    private suspend fun receive(response: HttpResponse): ByteArray {
        // A server in trouble, or asked too much, may be well again at the next attempt; a missing file stays missing.
        response.failWhenRefused()
        val status = response.status
        val length = response.contentLength()
        return when {
            status == HttpStatusCode.PartialContent && isRest(response) -> {
                take(response, checkNotNull(audio), arrived(), version)
            }

            status == HttpStatusCode.PartialContent || status == HttpStatusCode.RequestedRangeNotSatisfiable -> {
                // Not the rest that was asked for: the next attempt asks for all of it.
                version = null
                cut("Unexpected part of an audio file")
            }

            status != HttpStatusCode.OK -> {
                refuse("Audio unavailable: ${status.value}")
            }

            audio == null && (length == null || length !in 1..LONGEST) -> {
                all(response)
            }

            else -> {
                val file = audio ?: ArrivingAudio(length!!.toInt()).also { arriving.value = it }
                // A longer one may begin with all of this one, and would be kept without its end.
                if (length != file.length.toLong()) refuse("The audio file changed")
                take(response, file, 0, versionOf(response))
            }
        }
    }

    /** What the host does not give the length of is awaited: nothing would tell the end of it from a cut. */
    private suspend fun all(response: HttpResponse): ByteArray {
        val bytes = response.bodyAsBytes()
        if (!isMp3(bytes)) refuse("Not a recording")
        return bytes
    }

    /** Adds what [response], which is of the version [sent], holds from [start] on to [file]. */
    private suspend fun take(
        response: HttpResponse,
        file: ArrivingAudio,
        start: Int,
        sent: String?,
    ): ByteArray {
        val channel = response.bodyAsChannel()
        val buffer = ByteArray(BUFFER)
        var position = start
        while (position < file.length) {
            val count = channel.readAvailable(buffer, 0, buffer.size)
            if (count < 0) break
            val before = arrived()
            // The host has put another file in its place: the two are never spliced.
            if (!file.put(position, buffer, count)) refuse("The audio file changed")
            position += count
            if (arrived() > before) {
                progress = clock.markNow()
                // Not sooner: an answer that begins again may be another file, and be cut before that shows.
                version = sent
            }
        }
        if (!file.whole) cut("Incomplete audio response")
        // One that was not offered was not looked at.
        if (!isMp3(file.content())) refuse("Not a recording")
        return file.content()
    }

    /**
     * Gives [hear] what is here once [headStart] is over. It runs beside the transfer, which may be waiting then: for
     * bytes that are late, or to ask again after a cut.
     */
    private suspend fun offer(hear: suspend (ArrivingAudio) -> Unit) {
        delay(headStart)
        val file = arriving.filterNotNull().first()
        file.arrival.first { it.bytes >= HEAD }
        if (file.whole) return
        if (!isMp3(file.read(0, HEAD))) refuse("Not a recording")
        hear(file)
    }

    /** Whether a partial answer is the rest of what is here. Not every host heeds `If-Range`. */
    private fun isRest(response: HttpResponse): Boolean {
        val file = audio ?: return false
        val sent = versionOf(response)
        return response.headers[HttpHeaders.ContentRange] == "bytes ${arrived()}-${file.length - 1}/${file.length}" &&
            // A host may leave out the version it was asked for.
            (sent == null || sent == version)
    }

    /** Another attempt may bring the rest. */
    private fun cut(message: String): Nothing = throw UnansweredException(message)

    /** Another attempt would only bring the same. */
    private fun refuse(message: String): Nothing = throw RefusedAudioException(message)

    private companion object {
        const val ATTEMPTS = 3
        val PAUSE = 1.seconds

        /** In [PAUSE]s: a connection that comes back is soon noticed. */
        const val LONGEST_PAUSE = 4

        /** As long as the iPhone's player waits for a stream that stopped. */
        val PATIENCE = 30.seconds
        val SILENT_PATIENCE = 10.seconds

        /** What is here by then needs no other way of playing: the wait is short. */
        val HEAD_START = 500.milliseconds
        const val BUFFER = 16 * 1024
        const val HEAD = 4

        /** No ayah comes near it, and it is held in memory. */
        const val LONGEST = 32L * 1024 * 1024
    }
}

/** A weak tag cannot promise the same bytes. Without a version the file is asked for from its start, and compared. */
private fun versionOf(response: HttpResponse): String? =
    response.headers[HttpHeaders.ETag]?.takeUnless { it.startsWith("W/") }
        ?: response.headers[HttpHeaders.LastModified]

/** An answer that another attempt would only bring again: a missing file, the login page of a hotel. */
private class RefusedAudioException(
    message: String,
) : IOException(message)
