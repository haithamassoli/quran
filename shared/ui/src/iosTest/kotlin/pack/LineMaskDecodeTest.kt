package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.asSkiaBitmap
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

/**
 * Checks the iOS [decodeLineMask] on a hand-made PNG (the pack's images are licensed and never used as fixtures):
 * the mask must be an immutable 8-bit alpha bitmap that keeps every alpha value of the source.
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
    }
}
