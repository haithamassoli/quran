package com.haithamassoli.aywabayan.ui.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import com.haithamassoli.aywabayan.ui.designsystem.components.restingSwitch
import com.haithamassoli.aywabayan.ui.progress.levelColors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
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
        assertFalse(ayahColors(dark = false).isDark)
        assertTrue(ayahColors(dark = true).isDark)
        assertTrue(LightColors.background.luminance() > 0.5f)
        assertTrue(DarkColors.background.luminance() < 0.5f)
    }

    @Test
    fun aBackgroundAppliesToItsOwnThemeAlone() {
        for (style in OrnamentStyle.entries) {
            val light = appColors(dark = false, ornaments = style)
            val dark = appColors(dark = true, ornaments = style)
            assertSame(light, appColors(dark = false, blackBackground = true, ornaments = style))
            assertSame(dark, appColors(true, whiteBackground = true, ornaments = style, creamBackground = true))
        }
    }

    /** A switch for the cream page under a theme whose page is cream already would do nothing. */
    @Test
    fun theCreamPageIsOfferedWhereThePageHasAnotherColour() {
        for (style in OrnamentStyle.entries) {
            val page = ayahColors(dark = false, ornaments = style).quranBackground
            assertEquals(page != LightAyahColors.quranBackground, style.coloursPage, "$style")
        }
    }

    @Test
    fun aBackgroundColoursTheMenusAndTheSettingsWithThePage() {
        for (style in OrnamentStyle.entries) {
            val white = appColors(dark = false, whiteBackground = true, ornaments = style)
            assertEquals(Color.White, white.tokens.quranBackground)
            assertEquals(Color.White, white.tokens.quranBars)
            assertEquals(Color.White, white.tokens.secondaryGroupedBackground)
            assertEquals(Color.White, white.scheme.surfaceContainerLow)
            assertNotEquals(Color.White, white.tokens.dialogBackground)
            val black = appColors(dark = true, blackBackground = true, ornaments = style)
            assertEquals(Color(0xFF010101), black.tokens.quranBackground)
            assertEquals(Color(0xFF010101), black.tokens.quranBars)
            assertEquals(Color(0xFF010101), black.tokens.groupedBackground)
            assertNotEquals(Color(0xFF010101), black.tokens.dialogBackground)
            assertEquals(black.tokens.dialogBackground, black.scheme.surfaceContainerLow)
            val cream = appColors(dark = false, ornaments = style, creamBackground = true)
            assertEquals(LightAyahColors.quranBackground, cream.tokens.quranBackground)
            assertEquals(LightAyahColors.groupedBackground, cream.tokens.groupedBackground)
            assertEquals(LightColors.surfaceContainerLow, cream.scheme.surfaceContainerLow)
            assertEquals(LightAyahColors.selection, cream.tokens.selection)
            assertEquals(LightAyahColors.controlFill, cream.tokens.controlFill)
        }
    }

    /** All of it white, or all of it black, and a card or a dialog would have no edge. */
    @Test
    fun surfacesStandApartOnEveryBackground() {
        for ((where, colors) in everyBackground()) {
            with(colors.tokens) {
                assertNotEquals(groupedBackground, secondaryGroupedBackground, "Card, $where")
                assertNotEquals(quranBackground, quranSecondaryBackground, "Card on the page, $where")
                assertNotEquals(secondaryGroupedBackground, tertiaryBackground, "Badge on a card, $where")
                assertNotEquals(quranBars, tertiaryBackground, "Button on a bar, $where")
                assertTrue(quranBars != quranBackground || edge != Color.Transparent, "Bar, $where")
                assertTrue(
                    colors.scheme.surfaceContainerLow != quranBackground || edge != Color.Transparent,
                    "Menu, $where",
                )
            }
            with(colors.scheme) {
                assertNotEquals(surfaceContainerLowest, surfaceContainerHighest, "Resting switch, $where")
            }
        }
    }

    @Test
    fun theBrownAndTheGreenThemeKeepTheColoursOfTheApp() {
        for (style in listOf(OrnamentStyle.CLASSIC, OrnamentStyle.GREEN)) {
            assertSame(LightColors, appColors(dark = false, ornaments = style).scheme)
            assertSame(DarkColors, appColors(dark = true, ornaments = style).scheme)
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
    fun everyThemeKeepsTheColoursThatCarryAMeaning() {
        for (style in OrnamentStyle.entries) {
            for (dark in listOf(false, true)) {
                val app = ayahColors(dark)
                val themed = ayahColors(dark, ornaments = style)
                assertEquals(style, themed.ornaments)
                assertEquals(dark, themed.isDark)
                assertEquals(app.quranText, themed.quranText)
                assertEquals(meanings(app), meanings(themed))
            }
        }
    }

    @Test
    fun everyThemeIsReadableOnEveryBackground() {
        for ((where, app) in everyBackground()) {
            val colors = app.tokens
            val scheme = app.scheme
            val surfaces =
                with(colors) { listOf(quranBackground, quranBars, quranSecondaryBackground) } +
                    with(colors) { listOf(groupedBackground, secondaryGroupedBackground, dialogBackground) } +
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
            // A switch that is off, on its track and on what its row lies on: a card, or a sheet itself.
            for (surface in with(scheme) {
                listOf(surfaceContainerHighest, surfaceContainerLowest, surfaceContainerLow)
            } +
                colors.secondaryGroupedBackground) {
                assertContrast(CONTROL, scheme.restingSwitch, surface, "Switch, $where")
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
                assertContrast(TEXT, inversePrimary, inverseSurface, "Button of a notice, $where")
            }
        }
    }

    /** On the card of «النشاط», and on the tinted card in Settings, whose empty days are of the plain one. */
    @Test
    fun theLevelsOfADayAreToldApartOnEveryBackground() {
        for ((where, app) in everyBackground()) {
            for (none in with(app.tokens) { listOf(selection, secondaryGroupedBackground) }) {
                levelColors(app.scheme, none).zipWithNext().forEachIndexed { level, (less, more) ->
                    assertContrast(LEVELS, more, less, "Level ${level + 1}, $where")
                }
            }
        }
    }

    /** The app in every theme, on each background the reader can choose for it, with what to call it in a failure. */
    private fun everyBackground() =
        OrnamentStyle.entries.flatMap { style ->
            listOf(
                "$style, light" to appColors(dark = false, ornaments = style),
                "$style, white" to appColors(dark = false, whiteBackground = true, ornaments = style),
                "$style, cream" to appColors(dark = false, ornaments = style, creamBackground = true),
                "$style, dark" to appColors(dark = true, ornaments = style),
                "$style, black" to appColors(dark = true, blackBackground = true, ornaments = style),
            )
        }

    /** The tokens alone, where the background does not matter. */
    private fun ayahColors(
        dark: Boolean,
        ornaments: OrnamentStyle = OrnamentStyle.CLASSIC,
    ) = appColors(dark, ornaments = ornaments).tokens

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

        /** Between two levels of a day, which lie beside each other: a step seen, and not one of text on its ground. */
        const val LEVELS = 1.2f

        /** WCAG AA for the edge of a control. */
        const val CONTROL = 3f

        /** WCAG AAA, for what is read at length. */
        const val BODY = 7f
    }
}
