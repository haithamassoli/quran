package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.listening.AYAH_LINE_HEIGHT
import com.haithamassoli.aywabayan.core.listening.AyahFit
import com.haithamassoli.aywabayan.core.listening.AyahWords
import com.haithamassoli.aywabayan.ui.designsystem.Gold
import com.haithamassoli.aywabayan.ui.designsystem.Pearl

internal fun Dp.inDp(): Double = value.toDouble()

/** What the reader's text size in the system makes of the smallest ayah: Android enlarges large text less. */
@Composable
internal fun readerScale(): Double =
    with(LocalDensity.current) {
        MeasuredAt.toDp().value / MeasuredAt.value
    }.toDouble()

@Composable
private fun ayahStyle(hafs: FontFamily?): TextStyle =
    MaterialTheme.typography.bodyLarge.copy(
        fontFamily = hafs,
        lineHeight = AYAH_LINE_HEIGHT.em,
        textAlign = TextAlign.Center,
    )

/**
 * The widths of the words of [text], from one line that holds them all. The last word ends with the line and not with
 * the text: the ayah's number runs from left to right, where the position of the text's end is the platform's choice.
 */
@Composable
internal fun rememberAyahWords(
    text: String,
    hafs: FontFamily?,
): AyahWords {
    val measurer = rememberTextMeasurer(cacheSize = 1)
    val style = ayahStyle(hafs).copy(fontSize = MeasuredAt)
    val em = with(LocalDensity.current) { MeasuredAt.toPx() }
    return remember(text, style, measurer, em) {
        val line = measurer.measure(text, style, maxLines = 1)
        val spaces = text.indices.filter { text[it] == ' ' }
        // From the right, where the line starts.
        val from = { offset: Int -> (line.getLineRight(0) - line.getHorizontalPosition(offset, true)).toDouble() / em }
        val starts = listOf(0.0) + spaces.map { from(it + 1) }
        val ends = spaces.map(from) + (line.getLineRight(0) - line.getLineLeft(0)).toDouble() / em
        val gap = if (spaces.isEmpty()) 0.0 else starts[1] - ends[0]
        AyahWords(DoubleArray(starts.size) { ends[it] - starts[it] }, gap)
    }
}

@Composable
internal fun LitAyah(
    text: String,
    hafs: FontFamily?,
    fit: AyahFit,
    playing: Boolean,
    scroll: ScrollState,
    modifier: Modifier = Modifier,
) {
    val glow by animateFloatAsState(if (playing) 1f else 0f, tween(ARRIVAL))
    val density = LocalDensity.current
    Box(
        modifier
            .fillMaxWidth()
            .scrollIndicator(scroll)
            .verticalScroll(scroll)
            .padding(vertical = AyahEdge),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            Modifier.width(fit.width.dp),
            style =
                with(density) {
                    ayahStyle(hafs).copy(
                        fontSize = fit.size.dp.toSp(),
                        color = if (playing) Color.White else Pearl,
                        shadow =
                            Shadow(Gold.copy(alpha = 0.8f * glow), blurRadius = (fit.size * SHADOW).dp.toPx()),
                    )
                },
        )
    }
}

/**
 * The halo of the ayah being heard, in the middle of its stage and fainter behind a long one. No shade is needed under
 * the text: every scene keeps the stage dark (see NightSky), and a shade showed as a darker band on the lighter skies.
 * It stays inside the stage: cut off there, its edges showed as lines.
 */
@Composable
internal fun Modifier.readingLight(
    playing: Boolean,
    fit: AyahFit,
): Modifier {
    val glow by animateFloatAsState(if (playing) 1f else 0f, tween(ARRIVAL))
    return drawBehind {
        val halo = Gold.copy(alpha = glow * if (fit.lines > SHORT_LINES) LONG_HALO else SHORT_HALO)
        val spread = size.minDimension / 2
        drawCircle(Brush.radialGradient(listOf(halo, Color.Transparent), radius = spread), spread)
    }
}

/** Not before it is laid out, when the way is not known yet. */
internal fun ScrollState.canScroll(): Boolean = maxValue > 0 && maxValue < Int.MAX_VALUE

/** A quiet mark in the margin shows that more of this ayah is below the fold. */
private fun Modifier.scrollIndicator(scroll: ScrollState): Modifier =
    drawBehind {
        if (scroll.canScroll()) {
            val height = size.height * size.height / (size.height + scroll.maxValue)
            val top = (size.height - height) * scroll.value / scroll.maxValue
            val x = -10.dp.toPx()
            drawLine(Gold, Offset(x, top), Offset(x, top + height), 2.dp.toPx(), StrokeCap.Round)
        }
    }

/** Above and below the lines, inside what scrolls. */
internal val AyahEdge = 14.dp
private val MeasuredAt = 24.sp
private const val LONG_HALO = 0.08f
private const val SHORT_HALO = 0.17f
private const val SHORT_LINES = 2

/** The blur of the glow, in the text size: 9 dp at the size of a short ayah on a phone. */
private const val SHADOW = 0.26
