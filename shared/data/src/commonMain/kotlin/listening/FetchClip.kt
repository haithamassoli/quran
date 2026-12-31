package com.haithamassoli.aywabayan.data.listening

import com.haithamassoli.aywabayan.data.network.UnansweredException
import com.haithamassoli.aywabayan.data.network.answer
import com.haithamassoli.aywabayan.data.network.streamingClient
import com.haithamassoli.aywabayan.data.study.discardDownload
import com.haithamassoli.aywabayan.data.study.downloadResuming
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import okio.FileSystem
import okio.IOException
import okio.Path

// Only a stalled transfer fails, never a long one: the longest ayah has 4 MB, which take a minute at 0.5 Mbps. The limit
// is short because a listener waits for the ayah, and it is tried three times.
private val audioClient by lazy { streamingClient(STALL_MS) }

private const val STALL_MS = 10_000L

/**
 * Never cache an HTML error page or interrupted transfer as an offline ayah.
 *
 * @throws UnansweredException when asking again may help, though the client has tried three times.
 */
internal suspend fun fetchClip(
    url: String,
    http: HttpClient = audioClient,
): ByteArray {
    val response = http.answer(url)
    val bytes = response.body<ByteArray>()
    val length = response.contentLength()
    if (length != null && length != bytes.size.toLong()) throw UnansweredException("Incomplete audio response")
    if (response.status != HttpStatusCode.OK || !isMp3(bytes)) throw IOException("Not an audio response")
    return bytes
}

internal suspend fun fetchText(url: String): String {
    val response = audioClient.get(url)
    if (response.status != HttpStatusCode.OK) throw IOException("Timing unavailable: ${response.status.value}")
    return response.bodyAsText()
}

/**
 * Streams a surah to [target] through a partial file beside it, so memory stays flat and the file only appears once
 * it is whole. [progress] goes up to 1 when the server says how long the surah is. An error page or a cut transfer
 * stays out of the offline recitations, as with [fetchClip].
 *
 * What arrived before the connection was lost stays in the partial file, and the next call goes on from there:
 * a surah of 100 MB would never come over a link that is cut every 40. Whoever counts the downloads leaves it out
 * ([PARTIAL_SUFFIX]) and removes it in the end ([SurahRecitations]).
 */
internal suspend fun fetchFile(
    url: String,
    target: Path,
    progress: suspend (Float) -> Unit,
) {
    val files = FileSystem.SYSTEM
    val partial = partialOf(target)
    files.createDirectories(target.parent!!)
    var isCut = false
    try {
        isCut = !downloadResuming(url, partial, inPercents(progress), keep = true, accepts = ::isMp3)
        if (isCut) throw IOException("Incomplete audio response")
        files.atomicMove(partial, target)
    } finally {
        // A reader who stops the download wants no more of it, and a full disk needs the room.
        if (!isCut) discardDownload(partial)
    }
}

internal fun partialOf(target: Path) = target.parent!! / "${target.name}$PARTIAL_SUFFIX"

/** Reports each new percent: a surah arrives in thousands of pieces. It goes back when a surah has to start again. */
private fun inPercents(progress: suspend (Float) -> Unit): suspend (Float) -> Unit {
    var shown = 0
    return { fraction ->
        val percent = (fraction * PERCENT).toInt()
        if (percent != shown) {
            shown = percent
            progress(percent.toFloat() / PERCENT)
        }
    }
}

private const val PERCENT = 100

private const val FRAME_START = 0xff
private const val FRAME_MASK = 0xe0
private const val HEADER = 3

internal fun isMp3(bytes: ByteArray): Boolean =
    bytes.size > HEADER &&
        (
            bytes.decodeToString(0, HEADER) == "ID3" ||
                (bytes[0].toInt() and FRAME_START == FRAME_START && bytes[1].toInt() and FRAME_MASK == FRAME_MASK)
        )
