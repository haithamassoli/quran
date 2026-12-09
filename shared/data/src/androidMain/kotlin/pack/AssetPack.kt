package io.github.haithamassoli44.quran.data.pack

import android.content.res.AssetManager
import java.io.FileNotFoundException
import java.io.InputStream

/**
 * The data pack bundled as APK assets under `quran-data/`. AGP stores the PNG line images and ornaments
 * uncompressed, so reading them streams straight from the mapped file; fonts and databases are deflated and are
 * inflated while they are read.
 */
internal class AssetPack(
    private val assets: AssetManager,
) : BundledPack {
    override suspend fun read(path: String): ByteArray? = openOrNull(path)?.use { it.readBytes() }

    /** Opens pack file [path] for streaming; throws [FileNotFoundException] when it is not bundled. */
    fun open(path: String): InputStream = assets.open("$ASSET_DIRECTORY/$path")

    private fun openOrNull(path: String): InputStream? =
        try {
            open(path)
        } catch (_: FileNotFoundException) {
            null
        }

    private companion object {
        const val ASSET_DIRECTORY = "quran-data"
    }
}
