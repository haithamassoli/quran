package com.haithamassoli.aywabayan.ui.reader.rendering

import com.haithamassoli.aywabayan.ui.testing.page10Line3
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals

internal class TajweedPictureTest {
    private val s23 = PageGeometry.portrait(width = 1080, height = 2340)

    /** Line 3 of the page: the end of an ayah, its number, and the first two words of the next ayah. */
    private val glyphs = List(15) { if (it == 2) listOf("ﱁﱂﱃ", "ﱅﱆ") else emptyList() }

    @Test
    fun theWordsOfAnAyahEndWhereItsNumberStands() {
        val runs = tajweedRuns(page10Line3(), glyphs, s23)
        assertEquals(listOf("ﱁﱂﱃ", "ﱅﱆ"), runs.map { it.glyphs })
        // The frame of the number is 242..296 px in PageGeometryTest: between the two runs.
        assertEquals(listOf(308 to 1050, 30 to 230), runs.map { it.left.roundToInt() to it.right.roundToInt() })
        assertEquals(setOf(s23.lineTop(3) + 174 * 0.63f), runs.map { it.baseline }.toSet())
    }
}
