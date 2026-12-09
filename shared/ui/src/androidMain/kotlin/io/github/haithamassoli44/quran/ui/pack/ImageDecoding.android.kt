package io.github.haithamassoli44.quran.ui.pack

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

internal actual fun decodeLineMask(bytes: ByteArray): ImageBitmap {
    val decoded =
        requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)) { "Not a decodable line image" }
    // ALPHA_8 keeps only what the tint needs: 334 KB a line instead of 1.3 MB.
    val mask = decoded.extractAlpha()
    decoded.recycle()
    // Start the GPU upload now, on this background thread, rather than in the first frame that draws it.
    mask.prepareToDraw()
    return mask.asImageBitmap()
}

internal actual fun decodeOrnament(bytes: ByteArray): ImageBitmap {
    val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)) { "Not a decodable ornament" }
    // The surah frame alone is 3420×384 (5 MB): upload it now rather than in the middle of a swipe.
    bitmap.prepareToDraw()
    return bitmap.asImageBitmap()
}
