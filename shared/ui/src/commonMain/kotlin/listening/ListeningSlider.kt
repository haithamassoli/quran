package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.rememberReducedMotion
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_ayah
import com.haithamassoli.aywabayan.ui.resources.listening_of
import com.haithamassoli.aywabayan.ui.resources.listening_progress
import com.haithamassoli.aywabayan.ui.resources.listening_seek
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private const val MAX_DETENTS = 24

/**
 * A drag previews the destination; only releasing the slider interrupts the current audio request. The part already
 * heard waves while the voice is heard, as Material's wavy progress does, and lies flat while paused.
 */
@Composable
internal fun AyahSlider(
    key: AyahKey,
    playing: Boolean,
    heard: Color,
    seek: (Int) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val count = key.surahInfo.ayahCount
    val slider = remember(key.surah) { SliderState(key.ayah.toFloat(), 0, 1f..count.toFloat()) }
    var dragging by remember(key.surah) { mutableStateOf(false) }
    LaunchedEffect(key) { if (!dragging) slider.value = key.ayah.toFloat() }
    val label = stringResource(Res.string.listening_seek)
    val position = if (dragging) slider.value.roundToInt() else key.ayah
    val progress =
        stringResource(Res.string.listening_progress, position.toArabicIndicDigits(), count.toArabicIndicDigits())
    Column(Modifier.widthIn(max = GroupWidth).fillMaxWidth().padding(horizontal = 24.dp)) {
        Slider(
            state = slider,
            onValueChange = { value: Float ->
                // Al-Baqarah has 286 ayahs under one thumb: feel at most this many steps across the track.
                val detent = { at: Float -> ((at - 1) / count * MAX_DETENTS.coerceAtMost(count)).toInt() }
                if (detent(value) != detent(slider.value)) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                }
                dragging = true
                slider.value = value
            },
            onValueChangeFinished = {
                if (dragging) seek(slider.value.roundToInt())
                dragging = false
            },
            modifier =
                Modifier.fillMaxWidth().semantics {
                    contentDescription = label
                    stateDescription = progress
                },
            colors = SliderDefaults.colors(thumbColor = Pearl),
            track = { WavyTrack(it, heard, waving = playing && !dragging) },
        )
        // The slider says both numbers already.
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics {},
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            NumberPill(
                stringResource(Res.string.listening_ayah, position.toArabicIndicDigits()),
                heard.copy(alpha = 0.2f),
            )
            NumberPill(stringResource(Res.string.listening_of, count.toArabicIndicDigits()), Pearl.copy(alpha = 0.1f))
        }
    }
}

/**
 * The track spans the centre of the thumb at either end, as the slider lays it out; it is drawn from the start side,
 * the right in this layout. The wave travels towards the thumb, and only its drawing reads the moving phase. With
 * reduced motion the heard part lies flat, as it does while paused.
 */
@Composable
private fun WavyTrack(
    state: SliderState,
    heard: Color,
    waving: Boolean,
) {
    val moving = waving && !rememberReducedMotion()
    val amplitude by animateDpAsState(
        if (moving) WaveAmplitude else 0.dp,
        MaterialTheme.motionScheme.slowEffectsSpec(),
    )
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(moving) {
        if (!moving) return@LaunchedEffect
        val from = phase
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { phase = (from + (it - start) / WAVE_PERIOD_NANOS) % 1f }
        }
    }
    // One path for every frame: each frame only rewinds and refills it.
    val path = remember { Path() }
    // Its own layer: the phase changes every frame, and without one each frame redrew the whole screen it is
    // drawn into, the sky behind it included, instead of the track alone.
    Canvas(Modifier.fillMaxWidth().height(TrackHeight).graphicsLayer()) {
        drawTrack(state.coercedValueAsFraction, heard, amplitude.toPx(), phase, path)
    }
}

private fun DrawScope.drawTrack(
    fraction: Float,
    heardColor: Color,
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
        drawLine(Unheard, Offset(from, middle), Offset(from + toward * rest, middle), stroke, StrokeCap.Round)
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

/** Where the ayah stands and how many there are, each in a small tonal pill under its end of the track. */
@Composable
private fun NumberPill(
    text: String,
    container: Color,
) {
    Text(
        text,
        Modifier.background(container, CircleShape).padding(horizontal = 10.dp, vertical = 2.dp),
        color = Pearl,
        style = MaterialTheme.typography.labelLargeEmphasized,
    )
}

private val Unheard = Color.White.copy(alpha = 0.24f)
private val TrackHeight = 16.dp
private val TrackThickness = 4.dp
private val ThumbGap = 6.dp
private val WaveAmplitude = 3.dp
private val WaveLength = 24.dp
private val WaveStep = 2.dp
private const val WAVE_PERIOD_NANOS = 1_000_000_000f
