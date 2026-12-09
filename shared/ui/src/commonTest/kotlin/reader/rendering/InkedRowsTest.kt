package io.github.haithamassoli44.quran.ui.reader.rendering

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class InkedRowsTest {
    @Test
    fun findsTheFirstAndLastRowWithInk() {
        val image = pixels("...", ".:.", "...", "..#", "...")
        assertEquals(1..3, inkedRows(image, width = 3))
    }

    @Test
    fun aBlankImageHasNoInk() {
        assertNull(inkedRows(pixels("....", "....", "...."), width = 4))
    }

    /** ARGB pixels from rows of `.` (transparent white), `:` (alpha 1) and `#` (opaque black). */
    private fun pixels(vararg rows: String): IntArray =
        rows
            .flatMap { row ->
                row.map {
                    when (it) {
                        '.' -> 0x00FFFFFF
                        ':' -> 0x01000000
                        else -> 0xFF000000.toInt()
                    }
                }
            }.toIntArray()
}
