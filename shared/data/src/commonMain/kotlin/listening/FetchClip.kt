package com.haithamassoli.aywabayan.data.listening

import com.haithamassoli.aywabayan.data.network.downloadClient
import com.haithamassoli.aywabayan.data.network.streamingClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okio.BufferedSink
import okio.FileSystem
import okio.IOException
import okio.Path

private const val CLIP_TIMEOUT = 30_000L
private const val BUFFER = 64 * 1024

private val audioClient by lazy { downloadClient(CLIP_TIMEOUT) }

// A surah can be over 100 MB: only a stalled transfer fails, never a long one.
private val surahClient by lazy { streamingClient(CLIP_TIMEOUT) }

/** Never cache an HTML error page or interrupted transfer as an offline ayah. */
internal suspend fun fetchClip(url: String): ByteArray {
    val response = audioClient.get(url)
    val bytes = response.body<ByteArray>()
    val length = response.contentLength()
    val truncated = length != null && length != bytes.size.toLong()
    if (response.status != HttpStatusCode.OK || truncated || !isMp3(bytes)) {
        throw IOException("Incomplete audio response")
    }
    return bytes
}

internal suspend fun fetchText(url: String): String {
    val response = audioClient.get(url)
    if (response.status != HttpStatusCode.OK) throw IOException("Timing unavailable: ${response.status.value}")
    return response.bodyAsText()
}

/**
 * Streams a surah to [target] through a partial file beside it, so memory stays flat and the file only appears once
 * it is whole. [progress] goes up to 1 when the server says how long the surah is. The same checks as [fetchClip] keep
 * an error page or a cut transfer out of the offline recitations.
 */
internal suspend fun fetchFile(
    url: String,
    target: Path,
    progress: suspend (Float) -> Unit,
) {
    val files = FileSystem.SYSTEM
    val partial = target.parent!! / "${target.name}$PARTIAL_SUFFIX"
    files.createDirectories(target.parent!!)
    try {
        surahClient.prepareGet(url).execute { response ->
            if (response.status != HttpStatusCode.OK) throw IOException("Audio unavailable: ${response.status.value}")
            val length = response.contentLength()
            val report = inPercents(length, progress)
            val written = files.write(partial) { copyAudio(response.bodyAsChannel(), this, report) }
            if (written == 0L || (length != null && length != written)) throw IOException("Incomplete audio response")
        }
        files.atomicMove(partial, target)
    } finally {
        files.delete(partial)
    }
}

/** Copies a response body that opens like an MP3, and returns how many bytes it held. */
private suspend fun copyAudio(
    channel: ByteReadChannel,
    sink: BufferedSink,
    progress: suspend (Long) -> Unit,
): Long {
    val buffer = ByteArray(BUFFER)
    var filled = 0
    var read = 0
    // A slow link may hand over the first bytes one at a time: judge the header once it is whole.
    while (filled <= HEADER && read >= 0) {
        read = channel.readAvailable(buffer, filled, buffer.size - filled)
        if (read > 0) filled += read
    }
    if (filled > 0 && !isMp3(buffer.copyOf(filled))) throw IOException("Not an audio response")
    sink.write(buffer, 0, filled)
    var written = filled.toLong()
    while (read >= 0) {
        currentCoroutineContext().ensureActive()
        read = channel.readAvailable(buffer, 0, buffer.size)
        if (read > 0) {
            sink.write(buffer, 0, read)
            written += read
            progress(written)
        }
    }
    return written
}

/** Reports the bytes written of [length] at each new percent: a surah arrives in thousands of pieces. */
private fun inPercents(
    length: Long?,
    progress: suspend (Float) -> Unit,
): suspend (Long) -> Unit {
    if (length == null || length <= 0) return {}
    var shown = 0L
    return { written ->
        val percent = (written * PERCENT / length).coerceAtMost(PERCENT)
        if (percent > shown) {
            shown = percent
            progress(percent.toFloat() / PERCENT)
        }
    }
}

private const val PERCENT = 100L

private const val FRAME_START = 0xff
private const val FRAME_MASK = 0xe0
private const val HEADER = 3

internal fun isMp3(bytes: ByteArray): Boolean =
    bytes.size > HEADER &&
        (
            bytes.decodeToString(0, HEADER) == "ID3" ||
                (bytes[0].toInt() and FRAME_START == FRAME_START && bytes[1].toInt() and FRAME_MASK == FRAME_MASK)
        )
