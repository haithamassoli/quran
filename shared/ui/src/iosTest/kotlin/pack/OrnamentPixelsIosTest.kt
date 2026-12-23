package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.ui.graphics.asSkiaBitmap
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The frames of a page go through these pixels on their way to the screen, which iOS reads and writes with Skia. */
class OrnamentPixelsIosTest {
    private val decoded = decodeOrnamentPixels(PalettePngs.LINE.hexToByteArray())

    /** What the painter knows a part of a frame by is its exact colour, half-clear ones too. */
    @Test
    fun decodesTheExactColours() {
        assertEquals(PalettePngs.WIDTH, decoded.width)
        assertEquals(2, decoded.height)
        assertEquals(listOf(0xFF000000.toInt(), 0x80C81E1E.toInt(), 0x25000000), decoded.argb.slice(1..3))
    }

    @Test
    fun drawsWhatThePixelsHold() {
        val image = decoded.toImageBitmap()

        assertEquals(PalettePngs.WIDTH, image.width)
        assertEquals(2, image.height)
        // A mutable bitmap would be copied, and its texture uploaded again, on every draw.
        assertTrue(image.asSkiaBitmap().isImmutable)
        val drawn = IntArray(image.width * image.height).also(image::readPixels)
        assertEquals(PalettePngs.ALPHAS, drawn.map { it ushr 24 })
        // Premultiplied in between, which rounds a half-clear colour.
        for (shift in listOf(0, 8, 16)) {
            val (was, now) = listOf(decoded.argb[2], drawn[2]).map { (it ushr shift) and 0xFF }
            assertTrue(abs(was - now) <= 2, "$was became $now")
        }
    }
}
