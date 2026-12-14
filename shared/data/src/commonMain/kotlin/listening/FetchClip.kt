package com.haithamassoli.aywabayan.data.listening

import com.haithamassoli.aywabayan.data.network.downloadClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import okio.IOException

private const val CLIP_TIMEOUT = 30_000L

private val audioClient by lazy { downloadClient(CLIP_TIMEOUT) }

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

private const val FRAME_START = 0xff
private const val FRAME_MASK = 0xe0
private const val HEADER = 3

internal fun isMp3(bytes: ByteArray): Boolean =
    bytes.size > HEADER &&
        (
            bytes.decodeToString(0, HEADER) == "ID3" ||
                (bytes[0].toInt() and FRAME_START == FRAME_START && bytes[1].toInt() and FRAME_MASK == FRAME_MASK)
        )
