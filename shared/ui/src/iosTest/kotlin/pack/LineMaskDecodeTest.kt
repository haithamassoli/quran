package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.unit.IntRect
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.impl.use
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Checks the iOS [decodeLineMask] on a hand-made PNG:
 * the mask must be an immutable 8-bit alpha bitmap that keeps every alpha value of the source, and a page's masks
 * stack into one atlas, at full or half size ([stackLineMasks]).
 */
class LineMaskDecodeTest {
    @Test
    fun decodesAPalettePngToAnImmutableAlphaMask() {
        val mask = decodeLineMask(PALETTE_PNG.hexToByteArray())

        assertEquals(ImageBitmapConfig.Alpha8, mask.config)
        assertEquals(4, mask.width)
        assertEquals(2, mask.height)
        // A mutable bitmap would be copied, and its texture uploaded again, on every draw.
        assertTrue(mask.asSkiaBitmap().isImmutable, "the mask must be immutable")

        val pixels = IntArray(mask.width * mask.height)
        mask.readPixels(pixels)
        assertContentEquals(ALPHAS, pixels.map { it ushr 24 })
    }

    private fun alphas(png: String): List<Int> {
        val mask = decodeLineMask(png.hexToByteArray())
        val pixels = IntArray(mask.width * mask.height)
        mask.readPixels(pixels)
        return pixels.map { it ushr 24 }
    }

    @Test
    fun decodesEveryKindOfLineOfThePack() {
        assertContentEquals(ALPHAS, alphas(PalettePngs.LINE))
        assertContentEquals(ALPHAS, alphas(PalettePngs.LINE_IN_TWO_CHUNKS))
        assertContentEquals(ALPHAS, alphas(PalettePngs.FOUR_BITS))
        assertContentEquals(ALPHAS.take(6), alphas(PalettePngs.FOUR_BITS_ODD))
    }

    @Test
    fun decodesAnImageOfAnotherKindWithSkia() {
        assertContentEquals(ALPHAS, alphas(PalettePngs.FILTERED))
        assertContentEquals(ALPHAS, alphas(GRAY_ALPHA_PNG))
    }

    @Test
    fun writesNoOtherAndNoDamagedImageItself() {
        for ((what, bytes) in PalettePngs.notOfThePack()) {
            val image = PaletteImage.of(bytes) ?: continue
            Bitmap().use { bitmap ->
                assertTrue(bitmap.allocPixels(ImageInfo.makeA8(image.width, image.height)))
                assertFalse(assertNotNull(bitmap.peekPixels()).use { it.writeAlphas(image) }, what)
            }
        }
    }

    @Test
    fun stacksThePageLinesInOneImmutableAtlasApartByTheGap() {
        val line = { decodeLineMask(PALETTE_PNG.hexToByteArray()) }
        val lines = listOf(line(), null, line()) + List(12) { line() }
        val masks = stackLineMasks(page = 1, lines = lines, sample = 1)
        val atlas = assertNotNull(masks.atlas)

        assertEquals(ImageBitmapConfig.Alpha8, atlas.config)
        assertTrue(atlas.asSkiaBitmap().isImmutable, "the atlas must be immutable")
        assertEquals(IntRect(0, 0, 4, 2), masks.source(1))
        assertNull(masks.source(2))
        assertEquals(IntRect(0, 2 + ATLAS_GAP, 4, 4 + ATLAS_GAP), masks.source(3))
        assertEquals(14 * 2 + 13 * ATLAS_GAP, atlas.height)

        val third = IntArray(8)
        atlas.readPixels(third, startY = 2 + ATLAS_GAP, height = 2)
        assertContentEquals(ALPHAS, third.map { it ushr 24 })
        val gap = IntArray(4 * ATLAS_GAP)
        atlas.readPixels(gap, startY = 2, height = ATLAS_GAP)
        assertTrue(gap.all { it ushr 24 == 0 }, "the gap must stay transparent")
    }

    @Test
    fun aHalfSizeAtlasAveragesEachBlockOfFourPixels() {
        val lines = List(15) { decodeLineMask(PALETTE_PNG.hexToByteArray()) }
        val masks = stackLineMasks(page = 1, lines = lines, sample = 2)
        val atlas = assertNotNull(masks.atlas)

        assertEquals(IntRect(0, 0, 2, 1), masks.source(1))
        val pixels = IntArray(2)
        atlas.readPixels(pixels, height = 1)
        // (0 + 255 + 1 + 200) / 4 and (128 + 37 + 64 + 254) / 4, give or take the rounding.
        listOf(114, 121).zip(pixels.map { it ushr 24 }).forEach { (expected, actual) ->
            assertTrue(actual in expected - 2..expected + 2, "alpha $actual instead of about $expected")
        }
    }

    @Test
    fun refusesBytesThatAreNotAnImage() {
        assertFails { decodeLineMask(byteArrayOf(1, 2, 3, 4)) }
    }

    private companion object {
        /** The alpha of each pixel, row by row; the `tRNS` chunk of [PALETTE_PNG] gives palette entry i alpha i. */
        val ALPHAS = listOf(0, 255, 128, 37, 1, 200, 64, 254)

        /**
         * A 4×2 8-bit palette PNG with a `tRNS` chunk, the format of the pack's line images: pixel i uses palette
         * entry i, whose colours vary (black, red, green, white) so that only the alpha may survive the decode.
         */
        const val PALETTE_PNG =
            "89504e470d0a1a0a0000000d494844520000000400000002080300000048768d5100000018504c5445000000000000" +
                "000000c81e1e000000147828000000ffffff8c7f505c0000000874524e5300ff802501c840febf3c9cbe00000012" +
                "4944415478da6360606462666061656307000064001d3478b1770000000049454e44ae426082"

        /** The same alphas in an image without a palette, which only Skia reads. */
        const val GRAY_ALPHA_PNG =
            "89504e470d0a1a0a0000000d4948445200000004000000020804000000d5a1b5e80000001a4944415478da636060" +
                "60f8cfd0c0a0cac0c0c87082c181e11f001b2303ac4fb9b9f60000000049454e44ae426082"
    }
}
