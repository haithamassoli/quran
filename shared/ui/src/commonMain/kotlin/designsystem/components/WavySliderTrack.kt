package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.rememberLoopClock
import com.haithamassoli.aywabayan.ui.designsystem.rememberReducedMotion
import kotlin.math.PI
import kotlin.math.sin

/**
 * The track of a slider that follows a voice: the part already [heard] waves while the voice is heard, as Material's
 * wavy progress does, and lies flat while paused.
 *
 * The track spans the centre of the thumb at either end, as the slider lays it out; it is drawn from the start side,
 * the right in this layout. The wave travels towards the thumb in the steps of all that moves beside a voice
 * ([rememberLoopClock]), and only its drawing reads that clock, once there is a heard part to see. [covered] by a sheet,
 * the wave stops travelling and goes on from there. With reduced motion the heard part lies flat, as it does while
 * paused.
 */
@Composable
internal fun WavySliderTrack(
    state: SliderState,
    heard: Color,
    rest: Color,
    waving: Boolean,
    covered: Boolean = false,
) {
    val moving = waving && !rememberReducedMotion()
    val amplitude by animateDpAsState(
        if (moving) WaveAmplitude else 0.dp,
        MaterialTheme.motionScheme.slowEffectsSpec(),
    )
    var width by remember { mutableIntStateOf(0) }
    val gap = with(LocalDensity.current) { ThumbGap.toPx() }
    // At the first ayahs of a surah the thumb and the gap beside it leave nothing of the heard part.
    val seen by remember(state, gap) { derivedStateOf { width * state.coercedValueAsFraction > gap } }
    val clock = rememberLoopClock(moving && seen && !covered)
    // One path for every step: each only rewinds and refills it.
    val path = remember { Path() }
    // Its own layer: without one each step of the wave redrew the whole screen it is drawn into, the sky behind it
    // included, instead of the track alone.
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(TrackHeight)
            .onSizeChanged { width = it.width }
            .graphicsLayer(),
    ) {
        drawTrack(state.coercedValueAsFraction, heard, rest, amplitude.toPx(), clock() / WAVE_SECONDS % 1, path)
    }
}

private fun DrawScope.drawTrack(
    fraction: Float,
    heardColor: Color,
    restColor: Color,
    wave: Float,
    phase: Float,
    path: Path,
) {
    val rtl = layoutDirection == LayoutDirection.Rtl
    val width = size.width
    val middle = size.height / 2
    val stroke = TrackThickness.toPx()
    val gap = ThumbGap.toPx()
    // Measured from the start side: the right in this layout.
    val thumb = width * fraction
    val toward = if (rtl) -1f else 1f
    val origin = if (rtl) width else 0f
    val rest = width - thumb - gap
    if (rest > 0) {
        val from = origin + toward * (thumb + gap)
        drawLine(restColor, Offset(from, middle), Offset(from + toward * rest, middle), stroke, StrokeCap.Round)
    }
    val heard = thumb - gap
    if (heard <= 0) return
    if (wave == 0f) {
        drawLine(heardColor, Offset(origin, middle), Offset(origin + toward * heard, middle), stroke, StrokeCap.Round)
        return
    }
    val length = WaveLength.toPx()
    // A twelfth of a wave per segment still reads as a curve at this amplitude.
    val step = WaveStep.toPx()
    path.rewind()
    var distance = 0f
    while (true) {
        val y = middle + wave * sin(2 * PI.toFloat() * (distance / length - phase))
        val x = origin + toward * distance
        if (distance == 0f) path.moveTo(x, y) else path.lineTo(x, y)
        if (distance >= heard) break
        distance = (distance + step).coerceAtMost(heard)
    }
    drawPath(path, heardColor, style = Stroke(stroke, cap = StrokeCap.Round))
}

private val TrackHeight = 16.dp
private val TrackThickness = 4.dp
private val ThumbGap = 6.dp
private val WaveAmplitude = 3.dp
private val WaveLength = 24.dp
private val WaveStep = 2.dp

/** How long the wave takes to travel its own length. */
private const val WAVE_SECONDS = 1f
