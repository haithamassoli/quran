package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * One line of [text] that fades out over [fadeWidth] at its end edge when it does not fit, the way the Ayah app
 * shows Quran excerpts (`FadingTextView`). An ellipsis would cut a word of the Quran with a typographic mark;
 * a fade only hints that the excerpt goes on.
 *
 * Whether the text overflows is known only once it is measured, so it is read where the fade is drawn, never in
 * composition: the fade shows in the very frame the text first appears, and a row does not compose twice.
 */
@Composable
internal fun FadingText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    fadeWidth: Dp = 80.dp,
) {
    var overflows by remember(text) { mutableStateOf(false) }
    Text(
        text = text,
        color = color,
        style = style,
        // Wrapping (rather than `softWrap = false`) keeps the start of right-to-left text visible: an unwrapped
        // RTL paragraph is clipped at its start edge.
        maxLines = 1,
        overflow = TextOverflow.Clip,
        onTextLayout = { overflows = it.hasVisualOverflow },
        modifier = modifier.fadeOutAtEnd(enabled = { overflows }, width = fadeWidth),
    )
}

/**
 * Fades the end edge out while [enabled]. The mask needs the text alone in an offscreen buffer, so a layer is saved
 * around it only while fading: a row that fits draws straight to the canvas, with no layer of its own.
 */
private fun Modifier.fadeOutAtEnd(
    enabled: () -> Boolean,
    width: Dp,
): Modifier =
    drawWithCache {
        val fade = width.toPx().coerceAtMost(size.width)
        val brush =
            if (layoutDirection == LayoutDirection.Rtl) {
                Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Black, startX = 0f, endX = fade)
            } else {
                Brush.horizontalGradient(
                    0f to Color.Black,
                    1f to Color.Transparent,
                    startX = size.width - fade,
                    endX = size.width,
                )
            }
        val bounds = size.toRect()
        val layerPaint = Paint()
        onDrawWithContent {
            if (!enabled()) {
                drawContent()
                return@onDrawWithContent
            }
            drawContext.canvas.saveLayer(bounds, layerPaint)
            drawContent()
            // DstIn keeps the drawn text only where the mask is opaque.
            drawRect(brush = brush, blendMode = BlendMode.DstIn)
            drawContext.canvas.restore()
        }
    }
