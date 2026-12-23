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
 * moment without network would never finish on a train. Gives up, returning `false`, after [ATTEMPTS] attempts in
 * a row that brought nothing.
 *
 * @throws TafsirFileException when [target] cannot be written.
 */
internal suspend fun downloadResuming(
    url: String,
    target: Path,
    onProgress: (Float) -> Unit,
    http: HttpClient = client,
): Boolean {
    FileSystem.SYSTEM.writing { delete(target) }
    val transfer = Transfer(http, url, target, onProgress)
    var failures = 0
    while (failures < ATTEMPTS) {
        val before = transfer.written
        val outcome = transfer.attempt()
        if (outcome != Outcome.Cut) return outcome == Outcome.Whole
        failures = if (transfer.written > before) 1 else failures + 1
        if (failures < ATTEMPTS) delay(PAUSE * failures)
    }
    return false
}

private enum class Outcome { Whole, Cut, Refused }

private class Transfer(
    private val http: HttpClient,
    private val url: String,
    private val target: Path,
    private val onProgress: (Float) -> Unit,
) {
    var written = 0L
        private set
    private var version: String? = null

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

    private suspend fun request(): Outcome =
        http
            .prepareGet(url) {
                // The file is compressed already; a second layer would make its length and ranges meaningless.
                header(HttpHeaders.AcceptEncoding, "identity")
                val known = version
                if (written > 0 && known != null) {
                    header(HttpHeaders.Range, "bytes=$written-")
                    // A file replaced since the first part is sent whole.
                    header(HttpHeaders.IfRange, known)
                }
            }.execute(::receive)

    private suspend fun receive(response: HttpResponse): Outcome {
        // A server in trouble may be well again at the next attempt; a missing file stays missing.
        if (!response.status.isSuccess()) {
            return if (response.status.value >= SERVER_ERROR) Outcome.Cut else Outcome.Refused
        }
        val isRest = response.status == HttpStatusCode.PartialContent
        if (!isRest) written = 0
        // A weak tag cannot promise the same bytes, so without a strong one a cut transfer starts again.
        version = response.headers[HttpHeaders.ETag]?.takeUnless { it.startsWith("W/") }
            ?: response.headers[HttpHeaders.LastModified]
        val total = response.contentLength()?.plus(written)
        val channel = response.bodyAsChannel()
        val buffer = ByteArray(BUFFER)
        val sink = FileSystem.SYSTEM.writing { if (isRest) appendingSink(target) else sink(target) }.buffer()
        sink.use {
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = channel.readAvailable(buffer, 0, buffer.size)
                if (count < 0) break
                FileSystem.SYSTEM.writing { it.write(buffer, 0, count) }
                written += count
                if (total != null) onProgress(written.toFloat() / total)
            }
            FileSystem.SYSTEM.writing { it.flush() }
        }
        return if (written > 0 && (total == null || written == total)) Outcome.Whole else Outcome.Cut
    }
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
private const val ATTEMPTS = 4
private val PAUSE = 2.seconds
