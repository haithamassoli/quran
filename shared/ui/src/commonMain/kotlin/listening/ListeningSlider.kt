package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.Gold
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.components.WavySliderTrack
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_ayah
import com.haithamassoli.aywabayan.ui.resources.listening_excerpt_progress
import com.haithamassoli.aywabayan.ui.resources.listening_excerpt_until
import com.haithamassoli.aywabayan.ui.resources.listening_of
import com.haithamassoli.aywabayan.ui.resources.listening_progress
import com.haithamassoli.aywabayan.ui.resources.listening_seek
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val MAX_DETENTS = 24

/**
 * A drag previews the destination; only releasing the slider interrupts the current audio request. The part already
 * heard waves while the voice is heard, as Material's wavy progress does, and lies flat while paused. While a sheet has
 * it [covered] the wave stands still. In an excerpt it runs over the marks, whose ayahs may repeat, and says the ayah.
 */
@Composable
internal fun AyahSlider(
    state: ListeningState,
    playing: Boolean,
    heard: Color,
    seek: (Int) -> Unit,
    covered: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    val excerpt = state.excerpt?.excerpt
    // The whole surah, or the passage that is repeated.
    val reach = state.reach
    val count = reach.last - reach.first + 1
    // An excerpt of a single ayah has nowhere to move to, and a range needs two ends.
    val end = reach.last.coerceAtLeast(reach.first + 1).toFloat()
    val slider =
        remember(state.key.surah, excerpt, reach) { SliderState(state.place.toFloat(), 0, reach.first.toFloat()..end) }
    var dragging by remember(state.key.surah, excerpt, reach) { mutableStateOf(false) }
    LaunchedEffect(state.place) { if (!dragging) slider.value = state.place.toFloat() }
    val label = stringResource(Res.string.listening_seek)
    val place = if (dragging) slider.value.roundToInt().coerceAtMost(reach.last) else state.place
    val ayah = state.ayahAt(place).toArabicIndicDigits()
    val last = (excerpt?.ayahs?.last ?: reach.last).toArabicIndicDigits()
    val whole = excerpt == null && count == state.places
    val progress =
        stringResource(
            if (whole) Res.string.listening_progress else Res.string.listening_excerpt_progress,
            ayah,
            last,
        )
    Column(Modifier.widthIn(max = GroupWidth).fillMaxWidth().padding(horizontal = 24.dp)) {
        Slider(
            state = slider,
            enabled = count > 1,
            onValueChange = { value: Float ->
                // Al-Baqarah has 286 ayahs under one thumb: feel at most this many steps across the track.
                val detent = { at: Float -> ((at - reach.first) / count * MAX_DETENTS.coerceAtMost(count)).toInt() }
                if (detent(value) != detent(slider.value)) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                }
                dragging = true
                slider.value = value
            },
            onValueChangeFinished = {
                if (dragging) seek(slider.value.roundToInt().coerceAtMost(reach.last))
                dragging = false
            },
            modifier =
                Modifier.fillMaxWidth().semantics {
                    contentDescription = label
                    stateDescription = progress
                },
            colors = SliderDefaults.colors(thumbColor = Pearl),
            track = { WavySliderTrack(it, heard, Unheard, waving = playing && !dragging, covered) },
        )
        // The slider says both numbers already, and the tile which time it is.
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics {},
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NumberPill(
                stringResource(Res.string.listening_ayah, ayah),
                heard.copy(alpha = 0.2f),
            )
            state.repeat?.let { RepeatProgress(it, Gold, size = 9.dp) }
            val end = if (whole) Res.string.listening_of else Res.string.listening_excerpt_until
            NumberPill(stringResource(end, last), Pearl.copy(alpha = 0.1f))
        }
    }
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
