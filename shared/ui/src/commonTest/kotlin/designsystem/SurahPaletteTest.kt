package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class SurahPaletteTest {
    @Test
    fun pearlTextStaysReadableOnEveryPalette() {
        SurahPalettes.forEach { palette ->
            assertTrue(contrast(Pearl, palette.base) >= TEXT, "Pearl on ${palette.base}")
            assertTrue(contrast(Pearl, palette.mid) >= TEXT, "Pearl on ${palette.mid}")
        }
    }

    @Test
    fun thePlayIconStandsOutOnItsAccent() {
        SurahPalettes.forEach { palette ->
            assertTrue(contrast(palette.base, palette.accent) >= TEXT, "${palette.base} on ${palette.accent}")
        }
    }

    @Test
    fun neighbouringSurahsHaveDifferentColoursAndEachSurahKeepsItsOwn() {
        (1 until TOTAL_SURAHS).forEach { assertNotEquals(surahPalette(it), surahPalette(it + 1)) }
        assertEquals(surahPalette(18), surahPalette(18))
        assertEquals(SurahPalettes.first(), surahPalette(1))
    }

    private fun contrast(
        a: Color,
        b: Color,
    ): Float {
        val x = a.luminance() + 0.05f
        val y = b.luminance() + 0.05f
        return max(x, y) / min(x, y)
    }

    private companion object {
        const val TEXT = 4.5f
    }
}
