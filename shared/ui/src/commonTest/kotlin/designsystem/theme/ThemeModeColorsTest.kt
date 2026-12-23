package com.haithamassoli.aywabayan.ui.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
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
    fun creamBackgroundChangesOnlyThePageOfALightThemeThatColoursTheApp() {
        for (style in OrnamentStyle.entries) {
            val light = ayahColors(dark = false, ornaments = style)
            val cream = ayahColors(dark = false, ornaments = style, creamBackground = true)
            assertEquals(LightAyahColors.quranBackground, cream.quranBackground)
            assertEquals(light, cream.copy(quranBackground = light.quranBackground))
            assertEquals(style.coloursApp, light.quranBackground != cream.quranBackground)
            assertSame(
                ayahColors(dark = true, ornaments = style),
                ayahColors(dark = true, ornaments = style, creamBackground = true),
            )
        }
    }

    @Test
    fun theBrownAndTheGreenThemeKeepTheColoursOfTheApp() {
        for (style in listOf(OrnamentStyle.CLASSIC, OrnamentStyle.GREEN)) {
            assertSame(LightColors, colorScheme(dark = false, style))
            assertSame(DarkColors, colorScheme(dark = true, style))
            for (dark in listOf(false, true)) {
                val app = ayahColors(dark)
                val framed = ayahColors(dark, ornaments = style)
                assertEquals(
                    app,
                    framed.copy(
                        quranHeaderText = app.quranHeaderText,
                        quranMarkerText = app.quranMarkerText,
                        quranFooterText = app.quranFooterText,
                        ornaments = app.ornaments,
                    ),
                )
            }
        }
    }

    @Test
    fun everyThemeKeepsTheChosenPageAndTheColoursThatCarryAMeaning() {
        for (style in OrnamentStyle.entries) {
            for (dark in listOf(false, true)) {
                val app = ayahColors(dark)
                val themed = ayahColors(dark, ornaments = style)
                assertEquals(style, themed.ornaments)
                assertEquals(dark, themed.isDark)
                assertEquals(app.quranText, themed.quranText)
                assertEquals(meanings(app), meanings(themed))
            }
            assertEquals(
                Color(0xFF010101),
                ayahColors(dark = true, blackBackground = true, ornaments = style).quranBackground,
            )
            assertEquals(
                Color.White,
                ayahColors(dark = false, whiteBackground = true, ornaments = style).quranBackground,
            )
        }
    }

    @Test
    fun everyThemeIsReadableByDayAndByNight() {
        for (style in OrnamentStyle.entries) {
            for (dark in listOf(false, true)) {
                val where = "$style, dark: $dark"
                val colors = ayahColors(dark, ornaments = style)
                val scheme = colorScheme(dark, style)
                val surfaces =
                    with(colors) { listOf(quranBackground, quranBars, quranSecondaryBackground) } +
                        with(colors) { listOf(groupedBackground, secondaryGroupedBackground) } +
                        ayahColors(dark, ornaments = style, creamBackground = true).quranBackground +
                        with(
                            scheme,
                        ) { listOf(surface, surfaceContainerLow, surfaceContainerHigh, surfaceContainerHighest) }
                for (surface in surfaces) {
                    assertContrast(BODY, colors.text, surface, "Text, $where")
                    assertContrast(TEXT, colors.secondaryText, surface, "Second line, $where")
                    assertContrast(TEXT, colors.tint, surface, "Accent, $where")
                    assertContrast(TEXT, colors.redText, surface, "Error, $where")
                }
                val quoted = AnnotationColor.entries.map { colors.highlight(it).selection }
                for (behind in quoted + colors.quranSecondaryBackground) {
                    assertContrast(TEXT, colors.tafsirReference, behind, "Quotation, $where")
                }
                assertContrast(BODY, colors.quranText, colors.quranSelection, "Selected ayah, $where")
                assertContrast(TEXT, colors.tint, colors.tintHighlight, "Accent on its container, $where")
                for (fill in listOf(colors.tintHighlight, colors.quranSelection)) {
                    assertContrast(TEXT, colors.secondaryText, fill, "Second line of what is chosen, $where")
                }
                with(scheme) {
                    assertContrast(TEXT, onPrimary, primary, "Primary, $where")
                    assertContrast(TEXT, onPrimaryContainer, primaryContainer, "Primary container, $where")
                    assertContrast(TEXT, onSecondaryContainer, secondaryContainer, "Secondary container, $where")
                    assertContrast(TEXT, onTertiaryContainer, tertiaryContainer, "Tertiary container, $where")
                    assertContrast(TEXT, onErrorContainer, errorContainer, "Error container, $where")
                    assertContrast(TEXT, inverseOnSurface, inverseSurface, "Inverse surface, $where")
                }
            }
        }
    }

    private fun meanings(colors: AyahColors) =
        BookmarkColor.entries.map(colors::bookmark) + AnnotationColor.entries.map(colors::highlight) +
            colors.favorite + colors.note

    private fun assertContrast(
        least: Float,
        ink: Color,
        surface: Color,
        what: String,
    ) {
        val (dark, light) = listOf(ink.luminance(), surface.luminance()).sorted()
        val contrast = (light + 0.05f) / (dark + 0.05f)
        assertTrue(contrast >= least, "$what: $contrast")
    }

    private companion object {
        /** WCAG AA for text. */
        const val TEXT = 4.5f

        /** WCAG AAA, for what is read at length. */
        const val BODY = 7f
    }
}
