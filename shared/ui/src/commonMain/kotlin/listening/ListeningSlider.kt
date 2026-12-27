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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.components.WavySliderTrack
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_ayah
import com.haithamassoli.aywabayan.ui.resources.listening_of
import com.haithamassoli.aywabayan.ui.resources.listening_progress
import com.haithamassoli.aywabayan.ui.resources.listening_seek
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val MAX_DETENTS = 24

/**
 * A drag previews the destination; only releasing the slider interrupts the current audio request. The part already
 * heard waves while the voice is heard, as Material's wavy progress does, and lies flat while paused. While a sheet has
 * it [covered] the wave stands still.
 */
@Composable
internal fun AyahSlider(
    key: AyahKey,
    playing: Boolean,
    heard: Color,
    seek: (Int) -> Unit,
    covered: Boolean = false,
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
            track = { WavySliderTrack(it, heard, Unheard, waving = playing && !dragging, covered) },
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
