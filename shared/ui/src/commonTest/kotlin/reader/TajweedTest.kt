package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class TajweedTest {
    @Test
    fun fatihaSkipsMarkerGlyphsAndKeepsTheWholeFirstAyah() {
        val lines = TajweedLayout("1 digest 123 0,0,0,0,0,4+,4+,2+3+,4+1,2+3,4,2+,0,0,0").lines()
        assertTrue(lines[3].isEmpty())
        assertEquals(listOf("\uFC41\uFC42\uFC43\uFC44"), lines[5])
        assertEquals(listOf("\uFC4B\uFC4C", "\uFC4E\uFC4F\uFC50"), lines[7])
        assertEquals("\uFC57", lines[8].last())
        assertEquals("\uFC63", lines[11].single().last().toString())
    }

    @Test
    fun bothPalettesMatchTheKeyAndPreserveTheRestOfTheFont() {
        for (night in listOf(false, true)) {
            val bytes = ByteArray(68)
            bytes.applyTajweedPalette(2, night, Color.White)
            assertEquals(
                8,
                TajweedRule.entries
                    .map { it.color(night) }
                    .distinct()
                    .size,
            )
            for (rule in TajweedRule.entries) {
                for (slot in rule.slots) assertEquals(rule.color(night).toArgb(), bytes.paletteColor(slot))
            }
            // 13 is black in the fonts themselves: left alone, it hides letters of page 32 on a dark page.
            for (slot in listOf(0, 13, 14)) assertEquals(Color.White.toArgb(), bytes.paletteColor(slot))
            assertEquals(0, bytes.first().toInt())
            assertEquals(0, bytes.last().toInt())
        }
    }

    /** The ARGB colour of [slot] in a palette that starts at the second byte. */
    private fun ByteArray.paletteColor(slot: Int): Int =
        (3 downTo 0).fold(0) { acc, i -> (acc shl 8) or (this[2 + slot * 4 + i].toInt() and 255) }
}
