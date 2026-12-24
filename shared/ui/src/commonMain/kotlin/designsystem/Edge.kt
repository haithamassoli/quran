package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyahColors

/*
 * The line around what floats over the page in the page's own colour, on the white and the black background
 * ([AyahColors.edge]). In the other themes the tone of a bar sets it apart, and nothing is drawn.
 */

/** Traces [shape], the one the caller fills. */
@Composable
internal fun Modifier.edged(shape: Shape): Modifier {
    val stroke = AyWaBayanThemeTokens.colors.edgeStroke ?: return this
    return border(stroke, shape)
}

/** Under a bar that runs across the window. */
@Composable
internal fun Modifier.edgedBelow(): Modifier {
    val stroke = AyWaBayanThemeTokens.colors.edgeStroke ?: return this
    return drawWithContent {
        drawContent()
        val width = stroke.width.toPx()
        val y = size.height - width / 2
        drawLine(stroke.brush, Offset(0f, y), Offset(size.width, y), width)
    }
}

/** Along the page's side of a pane that stands at the right edge of the window. */
@Composable
internal fun Modifier.edgedBeside(): Modifier {
    val stroke = AyWaBayanThemeTokens.colors.edgeStroke ?: return this
    return drawWithContent {
        drawContent()
        val width = stroke.width.toPx()
        drawLine(stroke.brush, Offset(width / 2, 0f), Offset(width / 2, size.height), width)
    }
}

/** The same line for a component that draws its own border. */
internal val AyahColors.edgeStroke: BorderStroke?
    get() = if (edge == Color.Transparent) null else BorderStroke(EdgeWidth, edge)

private val EdgeWidth = 1.dp
