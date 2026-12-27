package com.haithamassoli.aywabayan.ui.pack

/** An ornament being worked on: [argb], not premultiplied, a row after a row of [width]. */
internal class OrnamentPixels(
    val argb: IntArray,
    val width: Int,
) {
    val height: Int get() = argb.size / width

    /** A copy of the [columns] at the right end, all there are when it has fewer. */
    fun rightEnd(columns: Int): OrnamentPixels {
        val kept = minOf(columns, width)
        val cut = IntArray(kept * height)
        for (y in 0 until height) argb.copyInto(cut, y * kept, (y + 1) * width - kept, (y + 1) * width)
        return OrnamentPixels(cut, kept)
    }

    /** Half as wide and as high, each pixel the mean of the four it replaces; an odd last row or column is left out. */
    fun halved(): OrnamentPixels {
        val columns = width / 2
        val rows = height / 2
        val half = IntArray(columns * rows)
        for (y in 0 until rows) {
            val top = 2 * y * width
            for (x in 0 until columns) {
                val at = top + 2 * x
                half[y * columns + x] = mean(argb[at], argb[at + 1], argb[at + width], argb[at + width + 1])
            }
        }
        return OrnamentPixels(half, columns)
    }
}

/**
 * The mean of four colours, each counted by how opaque it is: a clear one has no colour to give. It runs for each pixel
 * of a frame, so it creates nothing.
 */
private fun mean(
    a: Int,
    b: Int,
    c: Int,
    d: Int,
): Int {
    // The drawings are flat: most often the four are one.
    if (a == b && b == c && c == d) return a
    val alphas = (a ushr ALPHA) + (b ushr ALPHA) + (c ushr ALPHA) + (d ushr ALPHA)
    // Four clear ones weigh nothing: their mean is clear, whatever it is divided by but zero.
    val weight = maxOf(alphas, 1)

    fun channel(shift: Int): Int {
        val sum = weighed(a, shift) + weighed(b, shift) + weighed(c, shift) + weighed(d, shift)
        return (sum + weight / 2) / weight shl shift
    }
    return (((alphas + BLOCK / 2) / BLOCK) shl ALPHA) or channel(RED) or channel(GREEN) or channel(0)
}

private fun weighed(
    colour: Int,
    shift: Int,
): Int = ((colour ushr shift) and CHANNEL) * (colour ushr ALPHA)

/** The pixels that become one. */
private const val BLOCK = 4
private const val ALPHA = 24
private const val RED = 16
private const val GREEN = 8
private const val CHANNEL = 0xFF
