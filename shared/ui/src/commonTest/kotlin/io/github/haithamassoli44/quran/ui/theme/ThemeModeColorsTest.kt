package io.github.haithamassoli44.quran.ui.theme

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
        assertSame(DarkColors, ThemeMode.SYSTEM.colorScheme(isSystemDark = true))
        assertSame(LightColors, ThemeMode.SYSTEM.colorScheme(isSystemDark = false))
        assertTrue(ThemeMode.SYSTEM.isDark(isSystemDark = true))
        assertFalse(ThemeMode.SYSTEM.isDark(isSystemDark = false))
    }

    @Test
    fun explicitModesIgnoreTheSystemSetting() {
        for (isSystemDark in listOf(true, false)) {
            assertSame(LightColors, ThemeMode.LIGHT.colorScheme(isSystemDark))
            assertSame(DarkColors, ThemeMode.DARK.colorScheme(isSystemDark))
            assertSame(SepiaColors, ThemeMode.SEPIA.colorScheme(isSystemDark))
            assertFalse(ThemeMode.LIGHT.isDark(isSystemDark))
            assertTrue(ThemeMode.DARK.isDark(isSystemDark))
            assertFalse(ThemeMode.SEPIA.isDark(isSystemDark))
        }
    }

    @Test
    fun isDarkAgreesWithTheBackgroundOfTheScheme() {
        for (mode in ThemeMode.entries) {
            for (isSystemDark in listOf(true, false)) {
                val backgroundIsDark = mode.colorScheme(isSystemDark).background.luminance() < 0.5f
                assertEquals(backgroundIsDark, mode.isDark(isSystemDark), "$mode, system dark = $isSystemDark")
            }
        }
    }

    @Test
    fun theThreeSchemesAreDistinct() {
        val backgrounds = listOf(LightColors, DarkColors, SepiaColors).map { it.background }
        assertEquals(3, backgrounds.toSet().size)
    }
}
