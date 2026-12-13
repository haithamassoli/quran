package com.haithamassoli.aywabayan.data.mushaf

import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import okio.ByteString.Companion.toByteString
import okio.FileSystem
import okio.IOException
import okio.Path.Companion.toPath

/**
 * QCF 4 reuses the same character codes for different words on each page. Only the exact font paired
 * with our line breaks may reach the renderer, including when reading back an interrupted cache write.
 */
class TajweedFonts internal constructor(
    cacheDirectory: String,
    private val fetch: suspend (Int) -> ByteArray = ::downloadFont,
) {
    private val directory = cacheDirectory.toPath() / "qcf4"
    private val files = FileSystem.SYSTEM

    suspend fun page(
        number: Int,
        sha256: String,
    ): ByteArray =
        withContext(Dispatchers.IO) {
            require(Mushaf.isValidPage(number))
            val path = directory / "$number.ttf"
            val cached =
                try {
                    files.read(path) { readByteArray() }
                } catch (_: IOException) {
                    null
                }
            if (cached != null && cached.matches(sha256)) return@withContext cached

            val bytes = fetch(number)
            check(bytes.matches(sha256)) { "Unexpected QCF font for page $number" }
            try {
                files.createDirectories(directory)
                files.write(path) { write(bytes) }
            } catch (_: IOException) {
                // No disk space: the verified page can still be used for this visit.
            }
            bytes
        }
}

private fun ByteArray.matches(sha256: String) = toByteString().sha256().hex() == sha256

private val fontClient by lazy {
    HttpClient {
        install(HttpTimeout) { requestTimeoutMillis = 20_000 }
    }
}

private suspend fun downloadFont(number: Int): ByteArray {
    val response = fontClient.get("https://verses.quran.foundation/fonts/quran/hafs/v4/colrv1/ttf/p$number.ttf")
    check(response.status.isSuccess()) { "QCF download failed: ${response.status.value}" }
    return response.bodyAsBytes()
}
