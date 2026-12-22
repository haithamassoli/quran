package com.haithamassoli.aywabayan.ui.pack

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** [readPaletteAlphas] on hand-made PNGs. */
class PaletteAlphasTest {
    private fun alphas(
        png: ByteArray,
        width: Int = PalettePngs.WIDTH,
    ): List<Int>? =
        readPaletteAlphas(png) { readWidth, height, alphas ->
            assertEquals(width to 2, readWidth to height)
            alphas.take(width * 2).map { it.toUByte().toInt() }
        }

    @Test
    fun givesEachPixelTheAlphaOfItsPaletteEntry() {
        assertEquals(PalettePngs.ALPHAS, alphas(PalettePngs.LINE.hexToByteArray()))
    }

    @Test
    fun readsPixelsCutIntoSeveralChunks() {
        assertEquals(PalettePngs.ALPHAS, alphas(PalettePngs.LINE_IN_TWO_CHUNKS.hexToByteArray()))
    }

    @Test
    fun readsFourBitPixelsInRowsOfAnEvenAndAnOddWidth() {
        assertEquals(PalettePngs.ALPHAS, alphas(PalettePngs.FOUR_BITS.hexToByteArray()))
        val odd = alphas(PalettePngs.FOUR_BITS_ODD.hexToByteArray(), PalettePngs.ODD_WIDTH)
        assertEquals(PalettePngs.ALPHAS.take(2 * PalettePngs.ODD_WIDTH), odd)
    }

    @Test
    fun nothingOfTheLastImageStaysInTheNext() {
        // An array larger than the image, full of another one's bytes, is what the next line gets.
        LineArrays.clear()
        LineArrays.giveBack(ByteArray(LARGER) { OTHER })
        assertEquals(PalettePngs.ALPHAS, alphas(PalettePngs.LINE.hexToByteArray()))
        assertEquals(PalettePngs.ALPHAS, alphas(PalettePngs.LINE.hexToByteArray()))
    }

    @Test
    fun leavesOtherAndDamagedImagesToThePlatform() {
        for ((what, bytes) in PalettePngs.notOfThePack()) assertNull(alphas(bytes), what)
    }

    private companion object {
        const val LARGER = 64
        const val OTHER: Byte = 77
    }
}
