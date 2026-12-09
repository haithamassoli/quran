package io.github.haithamassoli44.quran.ui.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.haithamassoli44.quran.data.settings.ThemeMode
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
    fun blackBackgroundOnlyAppliesToTheDarkPage() {
        assertSame(LightAyahColors, ayahColors(dark = false, blackBackground = true))
        val black = ayahColors(dark = true, blackBackground = true)
        assertEquals(Color(0xFF010101), black.quranBackground)
        // The chrome keeps the regular dark colours.
        assertEquals(DarkAyahColors.quranBars, black.quranBars)
        assertEquals(DarkAyahColors.copy(quranBackground = black.quranBackground), black)
    }
}
