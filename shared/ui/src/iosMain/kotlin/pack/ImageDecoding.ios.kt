package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.unit.IntRect
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.IRect
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Pixmap
import org.jetbrains.skia.impl.use

/**
 * Decodes with Skia's [Codec] into an N32 scratch bitmap, then keeps only its alpha channel ([Bitmap.extractAlpha])
 * in an ALPHA_8 bitmap: 334 KB a 1440×232 line instead of 1.3 MB, in RAM and in the texture Skia uploads when the
 * line is first drawn. The scratch is needed because Skia's codecs only decode straight to ALPHA_8 from sources
 * that have no colour, and the pack's lines are palette PNGs.
 *
 * Not `decodeToImageBitmap()`: it goes through `Image.makeFromEncoded`, a lazy image that can keep a decoded N32
 * copy in Skia's resource cache, and ends in an N32 bitmap.
 */
internal actual fun decodeLineMask(bytes: ByteArray): ImageBitmap =
    // Every Skia object that is not returned is closed here: its native memory would otherwise wait for the
    // Kotlin/Native GC, which does not see it, and the scratch alone is 1.3 MB a line.
    Data.makeFromBytes(bytes).use { data ->
        Codec.makeFromData(data).use { codec ->
            Bitmap().use { argb ->
                check(argb.allocN32Pixels(codec.width, codec.height)) { "Cannot allocate a line image" }
                codec.readPixels(argb)
                argb.alphaMask().asComposeImageBitmap()
            }
        }
    }

/**
 * An immutable ALPHA_8 copy of this bitmap's alpha channel. Only a mask that is returned outlives this call, so
 * one that failed is closed here; it would otherwise hold its pixels until the collector found it.
 */
private fun Bitmap.alphaMask(): Bitmap {
    val mask = Bitmap()
    var returned = false
    try {
        check(extractAlpha(mask)) { "Cannot extract the alpha of a line image" }
        // Required: Compose wraps the bitmap in a new SkImage on every draw (Image.makeFromBitmap), which shares an
        // immutable bitmap's pixels and its cached texture but copies a mutable one each time.
        mask.setImmutable()
        returned = true
        return mask
    } finally {
        if (!returned) mask.close()
    }
}

internal actual fun drawLineAtlas(
    width: Int,
    height: Int,
    lines: List<Pair<ImageBitmap, IntRect>>,
): ImageBitmap {
    val atlas = Bitmap()
    var returned = false
    try {
        check(atlas.allocPixels(ImageInfo.makeA8(width, height))) { "Cannot allocate a page of line masks" }
        checkNotNull(atlas.peekPixels()) { "Cannot reach the pixels of a page of line masks" }.use { pixels ->
            lines.forEach { (line, rect) -> pixels.writeMask(line, rect) }
        }
        // Required: Compose wraps the bitmap in a new SkImage on every draw (Image.makeFromBitmap), which shares an
        // immutable bitmap's pixels and its cached texture but copies a mutable one each time.
        atlas.setImmutable()
        returned = true
        return atlas.asComposeImageBitmap()
    } finally {
        if (!returned) atlas.close()
    }
}

/**
 * Writes [line] into [rect] of these pixels: copied as it is at full size, else scaled with linear filtering, which at
 * exactly half the size averages each 2×2 block. No canvas: a copy of rows costs a fraction of drawing them.
 */
private fun Pixmap.writeMask(
    line: ImageBitmap,
    rect: IntRect,
) {
    Pixmap().use { target ->
        check(extractSubset(target, IRect.makeLTRB(rect.left, rect.top, rect.right, rect.bottom))) {
            "Cannot reach a line of the page's masks"
        }
        checkNotNull(line.asSkiaBitmap().peekPixels()) { "Cannot reach the pixels of a line mask" }.use { source ->
            val written =
                if (rect.width == line.width && rect.height == line.height) {
                    source.readPixels(target)
                } else {
                    source.scalePixels(target, FilterMipmap(FilterMode.LINEAR))
                }
            check(written) { "Cannot write a line into the page's masks" }
        }
    }
}

// Skia's native memory waits for the Kotlin/Native GC otherwise, which does not see it.
internal actual fun releaseLineMask(mask: ImageBitmap) {
    mask.asSkiaBitmap().close()
}

// Full colour, so N32. Skia uploads a raster image when it is first drawn; Compose has no earlier hook on iOS.
internal actual fun decodeOrnament(bytes: ByteArray): ImageBitmap = bytes.decodeToImageBitmap()
