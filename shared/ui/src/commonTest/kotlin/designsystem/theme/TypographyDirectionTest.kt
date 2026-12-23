package com.haithamassoli.aywabayan.ui.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class TypographyDirectionTest {
    private val Typography.styles
        get() =
            listOf(
                displayLarge,
                displayMedium,
                displaySmall,
                headlineLarge,
                headlineMedium,
                headlineSmall,
                titleLarge,
                titleMedium,
                titleSmall,
                bodyLarge,
                bodyMedium,
                bodySmall,
                labelLarge,
                labelMedium,
                labelSmall,
                displayLargeEmphasized,
                displayMediumEmphasized,
                displaySmallEmphasized,
                headlineLargeEmphasized,
                headlineMediumEmphasized,
                headlineSmallEmphasized,
                titleLargeEmphasized,
                titleMediumEmphasized,
                titleSmallEmphasized,
                bodyLargeEmphasized,
                bodyMediumEmphasized,
                bodySmallEmphasized,
                labelLargeEmphasized,
                labelMediumEmphasized,
                labelSmallEmphasized,
            )

    @Test
    fun everyStyleTakesItsDirectionFromItsText() {
        for (style in expressiveTypography(LayoutDirection.Rtl).styles) {
            assertEquals(TextDirection.Content, style.textDirection)
        }
    }

    // The right edge is where TextAlign.Start put every text while the layout forced right-to-left paragraphs.
    @Test
    fun everyStyleStaysOnTheStartSideOfTheLayout() {
        for (style in expressiveTypography(LayoutDirection.Rtl).styles) {
            assertEquals(TextAlign.Right, style.textAlign)
        }
        for (style in expressiveTypography(LayoutDirection.Ltr).styles) {
            assertEquals(TextAlign.Left, style.textAlign)
        }
    }

    // Lost, the headings would still look right to anyone who does not know the font's long final letters.
    @Test
    fun onlyTheHeadingStylesHaveTheHeadingLetters() {
        val typography = expressiveTypography(LayoutDirection.Rtl)
        for (style in listOf(typography.displaySmall, typography.headlineSmallEmphasized, typography.titleLarge)) {
            assertEquals(HEADING_FEATURES, style.fontFeatureSettings)
        }
        for (style in listOf(typography.titleMedium, typography.bodyLarge, typography.labelLarge)) {
            assertEquals(null, style.fontFeatureSettings)
        }
    }

    @Test
    fun emphasizedTitlesKeepTheirDistinctWeight() {
        val typography = expressiveTypography(LayoutDirection.Rtl)
        assertNotEquals(typography.titleLarge.fontWeight, typography.titleLargeEmphasized.fontWeight)
    }

    @Test
    fun theMaterialSizesAreKept() {
        val adjusted = expressiveTypography(LayoutDirection.Rtl)
        assertEquals(Typography().bodyLarge.fontSize, adjusted.bodyLarge.fontSize)
        assertEquals(16.sp, adjusted.bodyLarge.fontSize)
    }
}
