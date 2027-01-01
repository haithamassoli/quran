package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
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

/** The widths of the words of [text], which decide how large it can be. */
@Composable
internal fun rememberAyahWords(
    text: String,
    hafs: FontFamily?,
): AyahWords {
    val measurer = rememberTextMeasurer(cacheSize = 1)
    val style = ayahStyle(hafs).copy(fontSize = MeasuredAt)
    val em = with(LocalDensity.current) { MeasuredAt.toPx() }
    val fonts = LocalFontFamilyResolver.current
    return remember(text, style, em, fonts) { measurer.words(text, style, em) }
}

/**
 * From one line that holds them all. The last word ends with the line and not with the text: the ayah's number runs
 * from left to right, where the position of the text's end is the platform's choice.
 */
private fun TextMeasurer.words(
    text: String,
    style: TextStyle,
    em: Float,
): AyahWords {
    // Held to one line only if it breaks: for that limit iOS builds and shapes all of it a second time.
    val line = measure(text, style).takeIf { it.lineCount == 1 } ?: measure(text, style, maxLines = 1)
    val spaces = text.indices.filter { text[it] == ' ' }
    // From the right, where the line starts.
    val from = { offset: Int -> (line.getLineRight(0) - line.getHorizontalPosition(offset, true)).toDouble() / em }
    val starts = listOf(0.0) + spaces.map { from(it + 1) }
    val ends = spaces.map(from) + (line.getLineRight(0) - line.getLineLeft(0)).toDouble() / em
    val gap = if (spaces.isEmpty()) 0.0 else starts[1] - ends[0]
    return AyahWords(DoubleArray(starts.size) { ends[it] - starts[it] }, gap)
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
    Box(
        modifier
            .fillMaxWidth()
            .scrollIndicator(scroll)
            .verticalScroll(scroll)
            .padding(vertical = AyahEdge),
        contentAlignment = Alignment.Center,
    ) { AyahLetters(text, hafs, fit.size, playing, Modifier.width(fit.width.dp)) }
}

/** The lines of an ayah at the text [size] in dp, over their gold while it is heard. */
@Composable
internal fun AyahLetters(
    text: String,
    hafs: FontFamily?,
    size: Double,
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    var letters by remember { mutableStateOf<TextLayoutResult?>(null) }
    val density = LocalDensity.current
    Box(modifier) {
        Glow({ letters }, playing, blur = (size * SHADOW).dp, Modifier.matchParentSize())
        Text(
            text,
            Modifier.fillMaxWidth(),
            onTextLayout = { letters = it },
            style =
                with(density) {
                    ayahStyle(hafs).copy(
                        fontSize = size.dp.toSp(),
                        color = if (playing) Color.White else Pearl,
                    )
                },
        )
    }
}

/**
 * The gold around the [letters] while they are heard: their shadow alone, behind them in a layer that comes and goes.
 * The text cannot carry it itself: iOS builds and lays out a text again whenever its shadow changes, and one that fades
 * changes in every frame.
 *
 * The layer fades each drawing in it by itself, which looks the same as fading the colour of the shadow. One with a
 * buffer of its own is only as large as the text, and would cut the [blur] off at its edges. Where the opacity of a
 * layer does not reach a shadow ([layerFadesShadows]) its colour fades instead, drawn anew in every frame.
 */
@Composable
private fun Glow(
    letters: () -> TextLayoutResult?,
    playing: Boolean,
    blur: Dp,
    modifier: Modifier = Modifier,
) {
    // Read by the layer or by the drawing: its frames compose nothing.
    val glow = animateFloatAsState(if (playing) 1f else 0f, tween(ARRIVAL))
    // In a list most ayahs have none.
    val seen by remember { derivedStateOf { glow.value > 0f } }
    if (!seen && !playing) return
    val drawing = rememberGlowDrawing()
    Canvas(
        modifier.graphicsLayer {
            if (layerFadesShadows) {
                alpha = glow.value
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
        },
    ) {
        val strength = if (layerFadesShadows) 1f else glow.value
        if (strength == 0f) return@Canvas
        val shadow = Shadow(Gold.copy(alpha = GLOW * strength), blurRadius = blur.toPx())
        letters()?.let {
            with(drawing) { draw(it, shadow.blurRadius) { drawText(it, Unseen, shadow = shadow) } }
        }
    }
}

/**
 * Whether the opacity of a layer fades the shadow of a text in it. Up to Android 10 the letters take their shadow along
 * into the renderer, in a colour of its own that the layer does not change.
 */
internal expect val layerFadesShadows: Boolean

/**
 * The halo of the ayah being heard, in the middle of its room and of the given [strength]: fainter behind a long one.
 * No shade is needed under the text: every scene keeps the room dark (see NightSky), and a shade showed as a darker
 * band on the lighter skies. It stays inside the room: cut off there, its edges showed as lines.
 */
@Composable
internal fun Modifier.readingLight(
    playing: Boolean,
    strength: Float,
): Modifier {
    val glow by animateFloatAsState(if (playing) 1f else 0f, tween(ARRIVAL))
    return drawBehind {
        val halo = Gold.copy(alpha = glow * strength)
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
internal const val LONG_HALO = 0.08f
internal const val SHORT_HALO = 0.17f

/** The blur of the glow, in the text size: 9 dp at the size of a short ayah on a phone. */
private const val SHADOW = 0.26

/** Its opacity while the ayah is heard. */
private const val GLOW = 0.8f

/** The letters the glow is the shadow of, too faint to be seen. Android draws none for fully transparent ones. */
private val Unseen = Color.White.copy(alpha = 1 / 255f)
