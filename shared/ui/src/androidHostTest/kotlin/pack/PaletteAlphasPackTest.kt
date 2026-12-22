package com.haithamassoli.aywabayan.ui.pack

import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * [readPaletteAlphas] on the lines of the real pack: the same alphas as another decoder's (ImageIO), and no line left
 * to the platform. A pack encoded another way would still show, decoded at twice the cost, and only this test
 * would tell. Without a pack it skips itself, unless one was named.
 */
class PaletteAlphasPackTest {
    private val pack = File(System.getProperty("QURAN_PACK_DIR").orEmpty())
    private val required = System.getProperty("aywabayan.packRequired") == "true"

    @Test
    fun readsTheLinesOfThePackAsAnotherDecoderDoes() {
        val lines = File(pack, "lines")
        if (!lines.isDirectory) {
            check(!required) { "No data pack at $pack" }
            println("Skipped: no data pack at $pack")
            return
        }
        val sample = (1..604 step PAGE_STEP).flatMap { File(lines, "$it").listFiles().orEmpty().toList() }
        val read =
            sample.count { file ->
                readPaletteAlphas(file.readBytes()) { width, height, read ->
                    val image = ImageIO.read(file)
                    val expected = image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
                    val alphas = IntArray(width * height) { read[it].toInt() and 0xFF }
                    assertContentEquals(IntArray(expected.size) { expected[it] ushr 24 }, alphas, file.path)
                } != null
            }
        assertTrue(sample.isNotEmpty(), "no line images in $lines")
        assertEquals(sample.size, read, "lines read without the platform's decoder")
    }

    private companion object {
        /** Every page would take ten seconds. */
        const val PAGE_STEP = 9
    }
}
