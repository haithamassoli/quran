package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_download_recitation
import com.haithamassoli.aywabayan.ui.resources.ic_moon
import com.haithamassoli.aywabayan.ui.resources.ic_next_ayah
import com.haithamassoli.aywabayan.ui.resources.ic_pause
import com.haithamassoli.aywabayan.ui.resources.ic_previous_ayah
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.listen_pause
import com.haithamassoli.aywabayan.ui.resources.listening_downloads
import com.haithamassoli.aywabayan.ui.resources.listening_next_ayah
import com.haithamassoli.aywabayan.ui.resources.listening_play
import com.haithamassoli.aywabayan.ui.resources.listening_previous_ayah
import com.haithamassoli.aywabayan.ui.resources.listening_progress
import com.haithamassoli.aywabayan.ui.resources.listening_seek
import com.haithamassoli.aywabayan.ui.resources.listening_timer
import com.haithamassoli.aywabayan.ui.resources.pack_retry
import com.haithamassoli.aywabayan.ui.resources.study_audio_failed
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
internal fun ListeningControls(
    state: ListeningState,
    controller: ListeningController,
    open: (ListeningSheet) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (state.failed) {
            Text(
                stringResource(Res.string.study_audio_failed),
                Modifier.clickable { controller.toggle() }.padding(horizontal = 14.dp),
                color = Pearl,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        AyahSlider(state.key, controller::selectAyah)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val active = state.timer != SleepTimer.OFF
            val timer = stringResource(state.timer.label)
            IconButton(
                onClick = { open(ListeningSheet.TIMER) },
                modifier = Modifier.semantics { stateDescription = timer },
                colors = IconButtonDefaults.iconButtonColors(containerColor = if (active) Gold else Color.Transparent),
            ) {
                Icon(
                    painterResource(Res.drawable.ic_moon),
                    stringResource(Res.string.listening_timer),
                    tint = if (active) DeepInk else Pearl,
                )
            }
            StepButton(previous = true, enabled = state.key.ayah > 1, step = controller::previousAyah)
            PlayButton(state, controller::toggle)
            StepButton(
                previous = false,
                enabled = state.key.ayah < state.key.surahInfo.ayahCount,
                step = controller::nextAyah,
            )
            IconButton(onClick = { open(ListeningSheet.DOWNLOADS) }) {
                Icon(
                    painterResource(Res.drawable.ic_download_recitation),
                    stringResource(Res.string.listening_downloads),
                    tint = if (state.downloads.values.any { it.active }) Gold else Pearl,
                )
            }
        }
        SurahDial(state.key.surah, controller::selectSurah)
    }
}

@Composable
private fun PlayButton(
    state: ListeningState,
    toggle: () -> Unit,
) {
    val label =
        when {
            state.playing -> Res.string.listen_pause
            state.failed -> Res.string.pack_retry
            else -> Res.string.listening_play
        }
    val haptics = LocalHapticFeedback.current
    Box(
        Modifier
            .size(76.dp)
            .border(1.dp, Pearl.copy(alpha = 0.44f), CircleShape)
            .padding(6.dp)
            .clip(CircleShape)
            .background(Pearl)
            .clickable(role = Role.Button) {
                haptics.playbackToggled(state)
                toggle()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(if (state.playing) Res.drawable.ic_pause else Res.drawable.ic_study_play),
            stringResource(label),
            modifier = Modifier.size(36.dp),
            tint = DeepInk,
        )
        if (state.loading) CircularProgressIndicator(Modifier.size(58.dp), color = DeepInk, strokeWidth = 2.dp)
    }
}

@Composable
internal fun StepButton(
    previous: Boolean,
    enabled: Boolean,
    step: () -> Unit,
    tint: Color = Pearl,
) {
    val haptics = LocalHapticFeedback.current
    IconButton(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            step()
        },
        enabled = enabled,
    ) {
        Icon(
            painterResource(if (previous) Res.drawable.ic_previous_ayah else Res.drawable.ic_next_ayah),
            stringResource(if (previous) Res.string.listening_previous_ayah else Res.string.listening_next_ayah),
            modifier = Modifier.size(30.dp).mirroredInRtl(),
            tint = if (enabled) tint else tint.copy(alpha = 0.32f),
        )
    }
}

/** Only the reader's own taps and drags are felt. The audio moving on by itself never vibrates. */
internal fun HapticFeedback.playbackToggled(state: ListeningState) =
    performHapticFeedback(if (state.playing) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)

private const val MAX_DETENTS = 24

/** A drag previews the destination; only releasing the slider interrupts the current audio request. */
@Composable
private fun AyahSlider(
    key: AyahKey,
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
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(progress, style = MaterialTheme.typography.labelMedium, color = Pearl, maxLines = 1)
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
                Modifier.weight(1f).semantics {
                    contentDescription = label
                    stateDescription = progress
                },
            colors =
                SliderDefaults.colors(
                    thumbColor = Pearl,
                    activeTrackColor = Gold,
                    inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                ),
        )
    }
}
