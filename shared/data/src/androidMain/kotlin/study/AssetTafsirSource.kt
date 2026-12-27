package com.haithamassoli.aywabayan.data.study

import android.content.res.AssetManager
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import java.io.FileNotFoundException
import java.io.IOException

/**
 * Tafsir databases bundled as APK assets under [BUNDLED_TAFSIRS_DIRECTORY]/, which a development build does when
 * it is given `-Paywabayan.tafsirsDir` (docs/internals/books-and-reciters.md). Assets are not files, so they are
 * streamed rather than copied by path; the catalog size stands in for the length, which a deflated asset does not
 * report.
 */
internal class AssetTafsirSource(
    private val assets: AssetManager,
) : TafsirSource {
    // The bundled file names never change while the app runs, so the folder is listed once.
    private val bundled: Set<String> by lazy {
        try {
            assets.list(BUNDLED_TAFSIRS_DIRECTORY)?.toSet().orEmpty()
        } catch (_: IOException) {
            emptySet()
        }
    }

    override suspend fun has(slug: String): Boolean = "$slug.db" in bundled

    override suspend fun copyTo(
        slug: String,
        targetPath: String,
        onProgress: (Float) -> Unit,
    ) {
        val input =
            try {
                assets.open("$BUNDLED_TAFSIRS_DIRECTORY/$slug.db")
            } catch (_: FileNotFoundException) {
                throw sourceUnavailable(slug)
            } catch (e: IOException) {
                throw TafsirFileException("Could not open the bundled tafsir $slug: ${e.message}", e)
            }
        val size = DownloadableTafsirs.find(slug)?.sizeBytes ?: 0L
        input.use { copyStream(it, size, targetPath, onProgress) }
    }
}
