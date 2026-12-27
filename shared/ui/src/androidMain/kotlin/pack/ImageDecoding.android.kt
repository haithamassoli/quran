package com.haithamassoli.aywabayan.ui.pack

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntRect
import androidx.core.graphics.createBitmap
import java.nio.ByteBuffer

// Not uploaded: only the page's atlas is drawn (stackLineMasks).
internal actual fun decodeLineMask(bytes: ByteArray): ImageBitmap {
    val mask =
        readPaletteAlphas(bytes) { width, height, alphas ->
            // An alpha bitmap's rows are its width apart, as the alphas are: copyPixelsFromBuffer would refuse them
            // otherwise.
            createBitmap(width, height, Bitmap.Config.ALPHA_8).apply { copyPixelsFromBuffer(ByteBuffer.wrap(alphas)) }
        }
    return (mask ?: decodeWithSkia(bytes)).asImageBitmap()
}

/** ALPHA_8 keeps only what the tint needs, 334 KB a line, out of the 1.3 MB the platform decodes to. */
private fun decodeWithSkia(bytes: ByteArray): Bitmap {
    val decoded =
        requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)) { "Not a decodable line image" }
    return decoded.extractAlpha().also { decoded.recycle() }
}

internal actual fun drawLineAtlas(
    width: Int,
    height: Int,
    lines: List<Pair<ImageBitmap, IntRect>>,
): ImageBitmap {
    val halved = lines.any { (mask, rect) -> rect.width != mask.width || rect.height != mask.height }
    val atlas = if (halved) halvedAtlas(width, height, lines) else copiedAtlas(width, height, lines)
    // Ask HWUI to upload it now, asynchronously on its RenderThread, rather than in the first frame that draws it.
    atlas.prepareToDraw()
    return atlas.asImageBitmap()
}

/**
 * Full-size lines, drawn in place with a Canvas. An alpha bitmap draws as a mask of the paint's colour, opaque black:
 * its alpha is written as it is (SRC, no blending, no filtering). It needs no buffer besides the atlas, where copying
 * bytes through one would spend 5 MB of Java heap a page and leave the collector to return it.
 */
private fun copiedAtlas(
    width: Int,
    height: Int,
    lines: List<Pair<ImageBitmap, IntRect>>,
): Bitmap {
    val atlas = createBitmap(width, height, Bitmap.Config.ALPHA_8)
    val canvas = Canvas(atlas)
    val copy = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC) }
    for ((line, rect) in lines) {
        canvas.drawBitmap(line.asAndroidBitmap(), rect.left.toFloat(), rect.top.toFloat(), copy)
    }
    return atlas
}

/**
 * Lines at half their size, averaged byte by byte into a buffer of the atlas's size (a quarter of a full page's):
 * Skia's filtered drawing of an alpha bitmap took 23 ms a page on a Galaxy S23, this about 6.
 */
private fun halvedAtlas(
    width: Int,
    height: Int,
    lines: List<Pair<ImageBitmap, IntRect>>,
): Bitmap {
    val pixels = ByteArray(width * height)
    var line = ByteArray(0)
    for ((mask, rect) in lines) {
        val bitmap = mask.asAndroidBitmap()
        val size = bitmap.rowBytes * bitmap.height
        if (line.size < size) line = ByteArray(size)
        bitmap.copyPixelsToBuffer(ByteBuffer.wrap(line))
        halve(line, bitmap.rowBytes, pixels, width, rect)
        // Let go of each line once read, so that the lines, the bytes and the atlas are never all held at once.
        // stackLineMasks releases them again, which does nothing to a recycled bitmap.
        bitmap.recycle()
    }
    val atlas = createBitmap(width, height, Bitmap.Config.ALPHA_8)
    // An alpha bitmap's rows are its width apart, as in pixels: copyPixelsFromBuffer would refuse it otherwise.
    atlas.copyPixelsFromBuffer(ByteBuffer.wrap(pixels))
    return atlas
}

/**
 * Writes the line in [source] (rows [rowBytes] apart) into [rect] of [pixels] at half its size on each side, each
 * pixel the rounded mean of its 2×2 block: what bilinear filtering gives at exactly half the size, so the thin strokes
 * of the script stay whole.
 */
private fun halve(
    source: ByteArray,
    rowBytes: Int,
    pixels: ByteArray,
    width: Int,
    rect: IntRect,
) {
    for (y in 0 until rect.height) {
        val top = 2 * y * rowBytes
        val bottom = top + rowBytes
        val out = (rect.top + y) * width + rect.left
        for (x in 0 until rect.width) {
            val left = 2 * x
            val sum =
                (source[top + left].toInt() and BYTE) + (source[top + left + 1].toInt() and BYTE) +
                    (source[bottom + left].toInt() and BYTE) + (source[bottom + left + 1].toInt() and BYTE)
            pixels[out + x] = ((sum + 2) shr 2).toByte()
        }
    }
}

private const val BYTE = 0xFF

internal actual fun releaseLineMask(mask: ImageBitmap) = mask.asAndroidBitmap().recycle()

internal actual fun decodeOrnament(bytes: ByteArray): ImageBitmap {
    val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)) { "Not a decodable ornament" }
    // Uploaded now rather than in the middle of a swipe.
    bitmap.prepareToDraw()
    return bitmap.asImageBitmap()
}

internal actual fun decodeOrnamentPixels(bytes: ByteArray): OrnamentPixels {
    // Not premultiplied: the half-clear colours then come back exactly as the pack has them.
    val options = BitmapFactory.Options().apply { inPremultiplied = false }
    val source =
        requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)) { "Not a decodable ornament" }
    try {
        val pixels = IntArray(source.width * source.height)
        source.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
        return OrnamentPixels(pixels, source.width)
    } finally {
        source.recycle()
    }
}

internal actual fun OrnamentPixels.toImageBitmap(): ImageBitmap {
    val bitmap = Bitmap.createBitmap(argb, width, height, Bitmap.Config.ARGB_8888)
    // The surah's frame alone is more than a megabyte: uploaded now rather than in the middle of a swipe.
    bitmap.prepareToDraw()
    return bitmap.asImageBitmap()
}
