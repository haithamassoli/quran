package com.haithamassoli.aywabayan.data.study

import com.haithamassoli.aywabayan.data.network.streamingClient
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.buffer
import okio.use
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

// Only a stalled transfer fails, never a long one.
private val client by lazy { streamingClient(STALL_MS, retries = 0) }

/**
 * Downloads [url] to [target], going on from where a dropped connection stopped: starting 180 MB again for a
 * moment without network would never finish on a train. Gives up after [ATTEMPTS] attempts in a row that brought
 * nothing.
 *
 * With [keep] it also goes on from what an earlier call left in [target], and leaves there what it could not finish.
 * Beside it lies a note of the version it is part of, so a file that changed meanwhile is never spliced: the caller
 * removes both with [discardDownload] when it wants no more of it. As long as nothing arrives it gives up after
 * [FIRST_ATTEMPTS]: a reader without a connection should soon hear so.
 *
 * A file whose first bytes [accepts] refuses, such as the login page of a hotel, replaces nothing and is not retried.
 *
 * @throws TafsirFileException when [target] cannot be written.
 */
internal suspend fun downloadResuming(
    url: String,
    target: Path,
    onProgress: suspend (Float) -> Unit,
    http: HttpClient = client,
    keep: Boolean = false,
    accepts: (ByteArray) -> Boolean = { true },
): Outcome {
    if (!keep) FileSystem.SYSTEM.writing { delete(target) }
    val transfer = Transfer(http, url, target, onProgress, if (keep) versionNote(target) else null, accepts)
    var outcome = Outcome.Cut
    var failures = 0
    var patience = if (keep) FIRST_ATTEMPTS else ATTEMPTS
    while (outcome == Outcome.Cut && failures < patience) {
        if (failures > 0) delay(PAUSE * failures)
        val before = transfer.written
        outcome = transfer.attempt()
        if (transfer.written > before) {
            failures = 1
            patience = ATTEMPTS
        } else {
            failures++
        }
        if (outcome == Outcome.Cut && keep && transfer.startsOver) {
            // Nothing to go on from, now or later: more attempts would only fetch the same bytes again.
            discardDownload(target)
            outcome = Outcome.Refused
        }
    }
    if (outcome == Outcome.Whole && keep) deleteQuietly(versionNote(target))
    return outcome
}

/** Removes what [downloadResuming] kept in [target]. */
internal fun discardDownload(target: Path) {
    deleteQuietly(target)
    deleteQuietly(versionNote(target))
}

private fun versionNote(target: Path) = target.parent!! / "${target.name}.version"

/** [Cut] may be [Whole] after another call; what was [Refused] would only be refused again. */
internal enum class Outcome { Whole, Cut, Refused }

/** What a file is recognised by: the [name] its host gives this version, and its [length] where the host says it. */
private class Version(
    val name: String,
    val length: Long?,
) {
    override fun toString() = "$length $name"

    companion object {
        fun of(note: String) = Version(note.substringAfter(' '), note.substringBefore(' ').toLongOrNull())
    }
}

private class Transfer(
    private val http: HttpClient,
    private val url: String,
    private val target: Path,
    private val onProgress: suspend (Float) -> Unit,
    private val note: Path?,
    private val accepts: (ByteArray) -> Boolean,
) {
    private var version: Version? =
        note?.let { FileSystem.SYSTEM.writing { if (exists(it)) Version.of(read(it) { readUtf8() }) else null } }
    var written = if (version == null) 0L else sizeOnDisk()
        private set

    /** The host sends no rest of this file, or no version to ask for it with that lasts until the next attempt. */
    var startsOver = false
        private set
    private var hasBegun = false

    suspend fun attempt(): Outcome =
        try {
            request()
        } catch (e: CancellationException) {
            throw e
        } catch (e: TafsirFileException) {
            throw e
        } catch (
            // OkHttp and Darwin have different transport exceptions.
            @Suppress("TooGenericExceptionCaught") _: Exception,
        ) {
            currentCoroutineContext().ensureActive()
            Outcome.Cut
        }

    private suspend fun request(): Outcome {
        // What a failed write lost is not on the disk, whatever was counted.
        if (version != null) written = sizeOnDisk()
        return http
            .prepareGet(url) {
                // The file is compressed already; a second layer would make its length and ranges meaningless.
                header(HttpHeaders.AcceptEncoding, "identity")
                val known = version
                if (written > 0 && known != null) {
                    header(HttpHeaders.Range, "bytes=$written-")
                    // A file replaced since the first part is sent whole.
                    header(HttpHeaders.IfRange, known.name)
                }
            }.execute(::receive)
    }

    private suspend fun receive(response: HttpResponse): Outcome =
        when {
            !continues(response) -> {
                // What is here is not the beginning of the file there: the next attempt asks for all of it.
                version = null
                written = 0
                Outcome.Cut
            }

            // A server in trouble may be well again at the next attempt; a missing file stays missing.
            response.status.value >= SERVER_ERROR -> {
                Outcome.Cut
            }

            !response.status.isSuccess() -> {
                Outcome.Refused
            }

            else -> {
                store(response)
            }
        }

    private suspend fun store(response: HttpResponse): Outcome {
        val channel = response.bodyAsChannel()
        val buffer = ByteArray(BUFFER)
        val count = channel.readHead(buffer)
        return when {
            response.status == HttpStatusCode.PartialContent -> {
                append(channel, buffer, count, totalOf(response))
            }

            // Neither an empty answer nor a page replaces what is here.
            count < 0 -> {
                Outcome.Cut
            }

            !accepts(buffer.copyOf(count)) -> {
                Outcome.Refused
            }

            else -> {
                startOver(response)
                append(channel, buffer, count, response.contentLength())
            }
        }
    }

    /** Writes the [first] bytes, which are in [buffer] already, and all that follow. */
    private suspend fun append(
        channel: ByteReadChannel,
        buffer: ByteArray,
        first: Int,
        total: Long?,
    ): Outcome {
        var count = first
        // A part deleted since it was asked about stays deleted: its rest alone would pass for more of the file.
        FileSystem.SYSTEM.writing { appendingSink(target, mustExist = true) }.buffer().use {
            while (count >= 0) {
                currentCoroutineContext().ensureActive()
                FileSystem.SYSTEM.writing { it.write(buffer, 0, count) }
                written += count
                if (total != null) onProgress(written.toFloat() / total)
                count = channel.readAvailable(buffer, 0, buffer.size)
            }
            FileSystem.SYSTEM.writing { it.flush() }
        }
        val isWhole = written > 0 && (total == null || written == total) && written == sizeOnDisk()
        return if (isWhole) Outcome.Whole else Outcome.Cut
    }

    /** Whether the host has a rest to what is here, when that is what it answers about. */
    private fun continues(response: HttpResponse): Boolean =
        when (response.status) {
            HttpStatusCode.PartialContent -> isRest(response)
            HttpStatusCode.RequestedRangeNotSatisfiable -> written == 0L
            else -> true
        }

    /** Whether a partial answer is the rest of what is here. Not every host heeds `If-Range`. */
    private fun isRest(response: HttpResponse): Boolean {
        val isTag = version?.name?.startsWith('"') == true
        val sent = response.headers[if (isTag) HttpHeaders.ETag else HttpHeaders.LastModified]
        val length = version?.length
        return response.headers[HttpHeaders.ContentRange]?.startsWith("bytes $written-") == true &&
            // A host may leave out the version it was asked for.
            (sent == null || sent == version?.name) &&
            // A moved or a compressed file can have the same date.
            (length == null || length == totalOf(response))
    }

    /** The length of the whole file, of which a host may send less than the rest at once. */
    private fun totalOf(rest: HttpResponse): Long? =
        rest.headers[HttpHeaders.ContentRange]?.substringAfter('/')?.toLongOrNull()
            ?: rest.contentLength()?.plus(written)

    /**
     * Empties the file for a new one. The note goes first and comes back before any byte, so an app killed in between
     * leaves no bytes with the version of others.
     */
    private fun startOver(response: HttpResponse) {
        val sent = versionOf(response)
        startsOver = sent == null || hasBegun
        hasBegun = true
        FileSystem.SYSTEM.writing {
            note?.let(::delete)
            write(target) {}
            if (note != null && sent != null) write(note) { writeUtf8(sent.toString()) }
        }
        written = 0
        version = sent
    }

    /** A weak tag cannot promise the same bytes, so without a strong one a cut transfer starts again. */
    private fun versionOf(response: HttpResponse): Version? =
        (
            response.headers[HttpHeaders.ETag]?.takeUnless { it.startsWith("W/") }
                ?: response.headers[HttpHeaders.LastModified]
        )?.let { Version(it, response.contentLength()) }

    private fun sizeOnDisk() = FileSystem.SYSTEM.writing { metadataOrNull(target)?.size } ?: 0L
}

/**
 * Reads the first bytes, at least [HEAD] of them unless the body is shorter: a slow link may hand them over one at a
 * time. Returns how many, or -1 for an empty body.
 */
private suspend fun ByteReadChannel.readHead(buffer: ByteArray): Int {
    var filled = 0
    while (filled < HEAD) {
        val count = readAvailable(buffer, filled, buffer.size - filled)
        if (count < 0) break
        filled += count
    }
    return if (filled == 0) -1 else filled
}

/** A disk error is not a network error, though both are an [IOException] on the JVM. */
private inline fun <T> FileSystem.writing(action: FileSystem.() -> T): T =
    try {
        action()
    } catch (e: IOException) {
        throw TafsirFileException("Could not write the download: ${e.message}", e)
    }

private const val SERVER_ERROR = 500
private const val STALL_MS = 30_000L
private const val BUFFER = 64 * 1024
private const val HEAD = 4
private const val ATTEMPTS = 4
private const val FIRST_ATTEMPTS = 3
private val PAUSE = 2.seconds
