package com.haithamassoli.aywabayan.ui.pack

import kotlinx.coroutines.channels.Channel
import java.util.zip.DataFormatException
import java.util.zip.Inflater

/**
 * Gives [use] the alphas of the palette PNG [png], a byte a pixel, `width × height` from the start of an array that is
 * larger. [use] must copy what it keeps: the array is used again for the next image ([LineArrays]). `null`, without a
 * call, for an image that is not what [PaletteImage] reads.
 */
internal inline fun <T : Any> readPaletteAlphas(
    png: ByteArray,
    use: (width: Int, height: Int, alphas: ByteArray) -> T,
): T? {
    val image = PaletteImage.of(png) ?: return null
    val array = LineArrays.take((image.width + 1) * image.height)
    try {
        return if (image.readAlphas(array)) use(image.width, image.height, array) else null
    } finally {
        LineArrays.giveBack(array)
    }
}

/**
 * The arrays the lines are inflated into, kept between lines. A page decodes 15 lines of 334 KB: allocated anew they
 * are 5 MB of garbage a page turn, which doubled the collections of a fast swipe. A bitmap takes its pixels only all
 * at once, so there is no doing with less than a line.
 */
internal object LineArrays {
    /** As many as decode at once on a phone; what more take is garbage again. */
    private const val KEPT = 8

    // A channel used as a pool: it takes and gives without waiting, from any thread.
    private val free = Channel<ByteArray>(KEPT)

    /** An array of at least [size] bytes, holding anything. */
    fun take(size: Int): ByteArray = free.tryReceive().getOrNull()?.takeIf { it.size >= size } ?: ByteArray(size)

    fun giveBack(array: ByteArray) {
        free.trySend(array)
    }

    /** Lets go of the arrays when the system wants memory back. */
    fun clear() {
        while (free.tryReceive().isSuccess) Unit
    }
}

/** Inflates the pixels into [target] and turns them into their alphas there; `false` when they are not as expected. */
internal fun PaletteImage.readAlphas(target: ByteArray): Boolean {
    // The first byte of a row names its filter.
    val asExpected = inflate(target) == size && (0 until height).all { target[it * stride] == 0.toByte() }
    if (asExpected) {
        if (depth == FOUR_BITS) unpack(target)
        lookUp(target)
    }
    return asExpected
}

/** Inflates the zlib stream into [target]; returns the bytes written, -1 for a bad or a longer one. */
private fun PaletteImage.inflate(target: ByteArray): Int {
    val inflater = Inflater()
    return try {
        var written = 0
        for (part in data) {
            inflater.setInput(png, part.first, part.last - part.first + 1)
            written += inflater.fill(target, written)
        }
        if (inflater.finished()) written else -1
    } catch (_: DataFormatException) {
        -1
    } finally {
        inflater.end()
    }
}

/** Inflates the input it has into [target], from [start] on; returns the bytes written. */
private fun Inflater.fill(
    target: ByteArray,
    start: Int,
): Int {
    var at = start
    while (!finished() && !needsInput()) {
        val count = inflate(target, at, target.size - at)
        // No room left, or a dictionary the image does not have: the stream never finishes.
        if (count == 0) break
        at += count
    }
    return at - start
}

/**
 * Gives each 4-bit pixel a byte of its own, in place, still with one byte before each row: from the last to the
 * first, as a pixel only ever moves towards the end, over bytes already read.
 */
private fun PaletteImage.unpack(pixels: ByteArray) {
    for (row in height - 1 downTo 0) {
        val from = row * stride + 1
        val to = row * (width + 1) + 1
        for (pair in stride - 2 downTo 0) {
            val both = pixels[from + pair].toInt()
            // The second pixel of the last byte is not there in a row of an odd width.
            if (2 * pair + 1 < width) pixels[to + 2 * pair + 1] = (both and HALF_BYTE).toByte()
            pixels[to + 2 * pair] = (both shr FOUR_BITS and HALF_BYTE).toByte()
        }
    }
}

/**
 * Turns the entries in [pixels] into their alphas, without the byte before each row. In place as well: a pixel only
 * ever moves towards the start.
 */
private fun PaletteImage.lookUp(pixels: ByteArray) {
    val table = alphas
    var from = 0
    var to = 0
    repeat(height) {
        from++
        val end = to + width
        while (to < end) pixels[to++] = table[pixels[from++].toInt() and BYTE]
    }
}

private const val BYTE = 0xFF
private const val HALF_BYTE = 0x0F
