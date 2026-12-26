package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.ui.reminders.displayDigits

/** Whether the widget drawn has western digits; `null` in one that writes its numbers as the mushaf does. */
internal val LocalWidgetDigits = staticCompositionLocalOf<Boolean?> { null }

@Composable
private fun String.inWidgetDigits(): String = LocalWidgetDigits.current?.let { displayDigits(it) } ?: this

/** One line of a widget, in the phone's own font as the widgets are, cut where its room ends. */
@Composable
internal fun WidgetText(
    text: String,
    color: Color,
    size: TextUnit,
    modifier: Modifier = Modifier,
    bold: Boolean = true,
    centered: Boolean = false,
    lines: Int = 1,
) {
    Text(
        text.inWidgetDigits(),
        modifier,
        color = color,
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
        style = widgetStyle(size, bold, centered),
    )
}

/** A text as large as its room takes, up to [most]. */
@Composable
internal fun FittedText(
    text: String,
    color: Color,
    most: TextUnit,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
    lines: Int = Int.MAX_VALUE,
) {
    Text(
        text.inWidgetDigits(),
        modifier,
        color = color,
        maxLines = lines,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = most, stepSize = 1.sp),
        style = widgetStyle(most, bold = true, centered = centered),
    )
}

@Composable
private fun widgetStyle(
    size: TextUnit,
    bold: Boolean,
    centered: Boolean,
): TextStyle {
    // On top of the theme's style, which puts Arabic on the right.
    val base = MaterialTheme.typography.bodyMedium
    return base.copy(
        fontFamily = FontFamily.Default,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        fontSize = size,
        lineHeight = LINE_HEIGHT.em,
        letterSpacing = 0.sp,
        textAlign = if (centered) TextAlign.Center else base.textAlign,
    )
}

private const val LINE_HEIGHT = 1.35f
