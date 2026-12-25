package com.haithamassoli.aywabayan.ui.study.share

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap

/** What became of a request to save an image to the device's photos. */
internal enum class SaveResult {
    SAVED,

    /** The reader refused the app access to the photos, now or earlier. */
    DENIED,
    FAILED,
}

/**
 * Hands a PNG to the platform: the Android chooser or the iOS share sheet, and the device's photos (the gallery's
 * «آي وبيان» album on Android, the photo library on iOS). Both need the current activity or view controller, which
 * only the composition knows.
 */
internal interface ImageSharer {
    /**
     * Opens the share UI for [png], named [name] (without extension) where the receiving app shows a file name, with
     * [caption] as the text that goes with it. An app that takes one of the two leaves the other out.
     * Suspends while the image is written where the receiving app can read it.
     */
    suspend fun share(
        png: ByteArray,
        name: String,
        caption: String?,
    )

    /** Saves [png] to the photos, asking for access first where the platform needs it. */
    suspend fun save(
        png: ByteArray,
        name: String,
    ): SaveResult
}

@Composable
internal expect fun rememberImageSharer(): ImageSharer

/** [this] bitmap as PNG bytes. Slow for a large image: call it off the main thread. */
internal expect fun ImageBitmap.encodeToPng(): ByteArray
