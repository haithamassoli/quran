package com.haithamassoli.aywabayan.data.pack

import android.content.Context
import android.content.res.AssetManager
import android.content.res.Configuration
import java.io.FileNotFoundException
import java.io.InputStream

/**
 * The data pack bundled as APK assets under `quran-data/`. AGP stores the PNG line images and ornaments
 * uncompressed, so reading them streams straight from the mapped file; fonts and databases are deflated and are
 * inflated while they are read.
 *
 * @param manager gives the assets, asked for at the first read: that is off the main thread, and [packAssets] takes a
 *   few milliseconds.
 */
internal class AssetPack(
    manager: () -> AssetManager,
) : BundledPack {
    private val assets by lazy(manager)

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

/**
 * An [AssetManager] for the pack alone. Opening an asset holds a lock of its manager while the system looks the file
 * up in the APK, and the interface reads its texts and icons through the app's own manager, on the main thread: at a
 * cold start it stood waiting behind the 45 line images of the first pages.
 *
 * Android gives resources of another configuration a manager of their own, over the same APK. The configuration asks
 * for nothing new, only what is in force already; were the app's manager to come back all the same, everything would
 * still work, and wait as before.
 */
internal fun Context.packAssets(): AssetManager {
    val sameAsNow = Configuration().apply { fontScale = resources.configuration.fontScale }
    return createConfigurationContext(sameAsNow).assets
}
