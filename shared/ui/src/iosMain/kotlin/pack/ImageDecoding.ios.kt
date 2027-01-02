package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.unit.IntRect
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Data
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.IRect
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Pixmap
import org.jetbrains.skia.impl.use

/**
 * An ALPHA_8 bitmap of the line's ink: 334 KB a 1440×232 line. The pack's lines are written straight into it
 * ([writeAlphas]); an image of another kind is decoded by Skia first ([decodeWithSkia]).
 *
 * Not `decodeToImageBitmap()`: it goes through `Image.makeFromEncoded`, a lazy image that can keep a decoded N32
 * copy in Skia's resource cache, and ends in an N32 bitmap.
 */
internal actual fun decodeLineMask(bytes: ByteArray): ImageBitmap {
    val mask =
        PaletteImage.of(bytes)?.let { image ->
            newBitmap {
                check(allocPixels(ImageInfo.makeA8(image.width, image.height))) { "Cannot allocate a line image" }
                peekPixels()?.use { it.writeAlphas(image) } == true
            }
        }
    return (mask ?: decodeWithSkia(bytes)).asComposeImageBitmap()
}

/**
 * Decodes with Skia's [Codec] into an N32 scratch bitmap, then keeps only its alpha channel ([Bitmap.extractAlpha]).
 * The scratch, 1.3 MB a line, is needed because Skia's codecs only decode straight to ALPHA_8 from sources that have
 * no colour.
 */
private fun decodeWithSkia(bytes: ByteArray): Bitmap =
    // Every Skia object that is not returned is closed here: its native memory would otherwise wait for the
    // Kotlin/Native GC, which does not see it, and the scratch alone is 1.3 MB a line.
    Data.makeFromBytes(bytes).use { data ->
        Codec.makeFromData(data).use { codec ->
            Bitmap().use { argb ->
                check(argb.allocN32Pixels(codec.width, codec.height)) { "Cannot allocate a line image" }
                codec.readPixels(argb)
                checkNotNull(newBitmap { argb.extractAlpha(this) }) { "Cannot extract the alpha of a line image" }
            }
        }
    }

/**
 * A new immutable bitmap with the pixels [fill] gives it, `null` when it cannot. Only a bitmap that is returned
 * outlives this call, so another is closed here; it would otherwise hold its pixels until the collector found it.
 */
internal inline fun newBitmap(fill: Bitmap.() -> Boolean): Bitmap? {
    val bitmap = Bitmap()
    var returned = false
    try {
        if (!bitmap.fill()) return null
        // Required: Compose wraps the bitmap in a new SkImage on every draw (Image.makeFromBitmap), which shares an
        // immutable bitmap's pixels and its cached texture but copies a mutable one each time.
        bitmap.setImmutable()
        returned = true
        return bitmap
    } finally {
        if (!returned) bitmap.close()
    }
}

internal actual fun drawLineAtlas(
    width: Int,
    height: Int,
    lines: List<Pair<ImageBitmap, IntRect>>,
): ImageBitmap {
    val info = ImageInfo.makeA8(width, height)
    val atlas =
        newBitmap {
            check(allocPixels(info)) { "Cannot allocate a page of line masks" }
            checkNotNull(peekPixels()) { "Cannot reach the pixels of a page of line masks" }.use { pixels ->
                lines.forEach { (line, rect) -> pixels.writeMask(line, rect) }
            }
            true
        }
    return checkNotNull(atlas).asComposeImageBitmap()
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

internal actual fun decodeOrnamentPixels(bytes: ByteArray): OrnamentPixels =
    Data.makeFromBytes(bytes).use { data ->
        Codec.makeFromData(data).use { codec ->
            // Not premultiplied, so that the half-clear colours come back exactly as the pack has them.
            val pixels = IntArray(codec.width * codec.height)
            Bitmap().use { bitmap ->
                check(bitmap.allocPixels(argbInfo(codec.width, codec.height))) { "Cannot allocate an ornament" }
                codec.readPixels(bitmap)
                checkNotNull(bitmap.peekPixels()) { "Cannot reach the pixels of an ornament" }.use { decoded ->
                    pixels.asPixmap(codec.width) { check(decoded.readPixels(it)) { "Cannot read an ornament" } }
                }
            }
            OrnamentPixels(pixels, codec.width)
        }
    }

internal actual fun OrnamentPixels.toImageBitmap(): ImageBitmap {
    // Out here, as inside newBitmap these are the sizes of the new bitmap itself, still 0.
    val columns = width
    val info = ImageInfo.makeN32Premul(columns, height)
    val bitmap =
        newBitmap {
            check(allocPixels(info)) { "Cannot allocate a painted ornament" }
            checkNotNull(peekPixels()) { "Cannot reach the pixels of a painted ornament" }.use { target ->
                argb.asPixmap(columns) { check(it.readPixels(target)) { "Cannot write a painted ornament" } }
            }
            true
        }
    return checkNotNull(bitmap).asComposeImageBitmap()
}

/** Lets Skia read or write these ARGB integers where they lie, for as long as [block] runs. */
@OptIn(ExperimentalForeignApi::class)
private inline fun IntArray.asPixmap(
    width: Int,
    block: (Pixmap) -> Unit,
) = usePinned { pinned ->
    val height = size / width
    Pixmap.make(argbInfo(width, height), pinned.addressOf(0).rawValue, width * Int.SIZE_BYTES).use(block)
}

/** ARGB integers are bytes with the blue first in the memory of every device iOS runs on. */
private fun argbInfo(
    width: Int,
    height: Int,
) = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL)
