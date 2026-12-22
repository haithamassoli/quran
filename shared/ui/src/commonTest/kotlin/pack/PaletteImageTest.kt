package com.haithamassoli.aywabayan.ui.pack

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * [PaletteImage] on images whose damage the pixels do not show: they still inflate to the right number of bytes, and
 * the ink would be wrong, or the memory for a size no line has be taken first.
 */
class PaletteImageTest {
    private val line = PalettePngs.LINE.hexToByteArray()

    // Where the chunks of [line] lie, each with its length, name and checksum.
    private val header = line.copyOfRange(0, 33)
    private val palette = line.copyOfRange(33, 69)
    private val alphas = line.copyOfRange(69, 89)
    private val pixels = line.copyOfRange(89, 119)
    private val end = line.copyOfRange(119, line.size)

    /** A palette of a single colour, for eight alphas. */
    private val shortPalette = byteArrayOf(0, 0, 0, 3) + palette.copyOfRange(4, 11) + ByteArray(4)

    private val noAlphas = ByteArray(4) + alphas.copyOfRange(4, 8) + ByteArray(4)
    private val longEnd = byteArrayOf(0, 0, 0, 1) + end.copyOfRange(4, 8) + ByteArray(5)

    @Test
    fun takesTheChunksOfALineInTheirOrder() {
        val image = assertNotNull(PaletteImage.of(header + palette + alphas + pixels + end))
        assertEquals(listOf(4, 2, 8), listOf(image.width, image.height, image.depth))
        assertEquals(PalettePngs.ALPHAS, image.alphas.take(8).map { it.toInt() and 0xFF })
    }

    @Test
    fun takesNoImageWhosePaletteCannotBeRight() {
        assertNull(PaletteImage.of(header + alphas + pixels + end), "no palette")
        assertNull(PaletteImage.of(header + alphas + palette + pixels + end), "alphas before the palette")
        assertNull(PaletteImage.of(header + palette + pixels + alphas + end), "alphas after the pixels")
        assertNull(PaletteImage.of(header + palette + alphas + alphas + pixels + end), "alphas twice")
        assertNull(PaletteImage.of(header + shortPalette + alphas + pixels + end), "more alphas than colours")
        assertNull(PaletteImage.of(header + noAlphas + palette + pixels + end), "no alphas, before the palette")
        assertNull(PaletteImage.of(header + palette + alphas + pixels + longEnd), "an end that holds something")
    }

    @Test
    fun takesNoImageLargerThanAnyLine() {
        // 16 128 × 16 128 pixels, 260 MB of them, claimed by a file of 131 bytes.
        val claimed = header.copyOf()
        for (side in listOf(16, 20)) byteArrayOf(0, 0, 63, 0).copyInto(claimed, side)
        assertNull(PaletteImage.of(claimed + palette + alphas + pixels + end))
    }
}
