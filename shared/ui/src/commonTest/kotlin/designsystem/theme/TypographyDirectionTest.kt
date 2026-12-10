package io.github.haithamassoli44.quran.ui.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals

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
            )

    @Test
    fun everyStyleTakesItsDirectionFromItsText() {
        for (style in Typography().withContentDirection(LayoutDirection.Rtl).styles) {
            assertEquals(TextDirection.Content, style.textDirection)
        }
    }

    // The right edge is where TextAlign.Start put every text while the layout forced right-to-left paragraphs.
    @Test
    fun everyStyleStaysOnTheStartSideOfTheLayout() {
        for (style in Typography().withContentDirection(LayoutDirection.Rtl).styles) {
            assertEquals(TextAlign.Right, style.textAlign)
        }
        for (style in Typography().withContentDirection(LayoutDirection.Ltr).styles) {
            assertEquals(TextAlign.Left, style.textAlign)
        }
    }

    @Test
    fun theMaterialSizesAreKept() {
        val adjusted = Typography().withContentDirection(LayoutDirection.Rtl)
        assertEquals(Typography().bodyLarge.fontSize, adjusted.bodyLarge.fontSize)
        assertEquals(16.sp, adjusted.bodyLarge.fontSize)
    }
}
