package com.haithamassoli.aywabayan.ui.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ThemeModeColorsTest {
    @Test
    fun systemFollowsTheSystemSetting() {
        assertTrue(ThemeMode.SYSTEM.isDark(isSystemDark = true))
        assertFalse(ThemeMode.SYSTEM.isDark(isSystemDark = false))
    }

    @Test
    fun explicitModesIgnoreTheSystemSetting() {
        for (isSystemDark in listOf(true, false)) {
            assertFalse(ThemeMode.LIGHT.isDark(isSystemDark))
            assertTrue(ThemeMode.DARK.isDark(isSystemDark))
        }
    }

    @Test
    fun ayahColorsMatchTheMaterialSchemeOfTheSameMode() {
        assertFalse(ayahColors(dark = false, blackBackground = false).isDark)
        assertTrue(ayahColors(dark = true, blackBackground = false).isDark)
        assertTrue(LightColors.background.luminance() > 0.5f)
        assertTrue(DarkColors.background.luminance() < 0.5f)
    }

    @Test
    fun tafsirQuotationsContrastWithTheirCardsInEveryTheme() {
        for (colors in listOf(LightAyahColors, DarkAyahColors, BlackAyahColors)) {
            val ink = colors.tafsirReference.luminance()
            val card = colors.quranSecondaryBackground.luminance()
            val contrast = (maxOf(ink, card) + 0.05f) / (minOf(ink, card) + 0.05f)
            assertTrue(contrast >= 4.5f, "Quotation contrast was $contrast")
        }
    }

    @Test
    fun blackBackgroundOnlyAppliesToTheDarkPage() {
        assertSame(LightAyahColors, ayahColors(dark = false, blackBackground = true))
        val black = ayahColors(dark = true, blackBackground = true)
        assertEquals(Color(0xFF010101), black.quranBackground)
        // The chrome keeps the regular dark colours.
        assertEquals(DarkAyahColors.quranBars, black.quranBars)
        assertEquals(DarkAyahColors.copy(quranBackground = black.quranBackground), black)
    }

    @Test
    fun whiteBackgroundOnlyAppliesToTheLightPage() {
        assertSame(DarkAyahColors, ayahColors(dark = true, whiteBackground = true))
        val white = ayahColors(dark = false, whiteBackground = true)
        assertEquals(Color.White, white.quranBackground)
        // The chrome keeps the regular light colours.
        assertEquals(LightAyahColors.copy(quranBackground = Color.White), white)
    }

    @Test
    fun thePaintedFramesKeepTheThemeAndThePage() {
        for (style in OrnamentStyle.entries) {
            for (dark in listOf(false, true)) {
                for ((black, white) in listOf(false to false, false to true, true to false, true to true)) {
                    val classic = ayahColors(dark, black, white)
                    val painted = ayahColors(dark, black, white, style)
                    assertEquals(style, painted.ornaments)
                    assertEquals(classic.isDark to classic.quranBackground, painted.isDark to painted.quranBackground)
                    assertEquals(classic.quranText, painted.quranText)
                }
            }
        }
    }
}
