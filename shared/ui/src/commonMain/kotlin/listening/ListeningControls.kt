package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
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
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.ActionGroup
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupAction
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
import com.haithamassoli.aywabayan.ui.resources.listening_speed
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
    dial: Boolean = true,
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
        Transport(state, controller)
        Settings(state, open)
        if (dial) SurahDial(state.key.surah, controller::selectSurah)
    }
}

/** The recitation is what this screen is for: its button is the largest, and changes shape while it plays. */
@Composable
private fun Transport(
    state: ListeningState,
    controller: ListeningController,
) {
    val haptics = LocalHapticFeedback.current
    val step = { previous: Boolean ->
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        if (previous) controller.previousAyah() else controller.nextAyah()
    }
    ActionGroup(
        listOf(
            stepAction(previous = true, enabled = state.key.ayah > 1) { step(true) },
            GroupAction(
                label =
                    stringResource(
                        when {
                            state.playing -> Res.string.listen_pause
                            state.failed -> Res.string.pack_retry
                            else -> Res.string.listening_play
                        },
                    ),
                colors = IconButtonDefaults.filledIconButtonColors(Pearl, DeepInk),
                onClick = {
                    haptics.playbackToggled(state)
                    controller.toggle()
                },
                height = PlayHeight,
                share = PLAY_SHARE,
                squarer = state.playing,
            ) {
                if (state.loading) LoadingIndicator(Modifier.size(64.dp), DeepInk.copy(alpha = 0.22f))
                Icon(
                    painterResource(if (state.playing) Res.drawable.ic_pause else Res.drawable.ic_study_play),
                    null,
                    Modifier.size(40.dp),
                )
            },
            stepAction(previous = false, enabled = state.key.ayah < state.key.surahInfo.ayahCount) { step(false) },
        ),
        Modifier.widthIn(max = GroupWidth).padding(horizontal = 24.dp).padding(top = 4.dp),
    )
}

@Composable
private fun stepAction(
    previous: Boolean,
    enabled: Boolean,
    step: () -> Unit,
) = GroupAction(
    stringResource(if (previous) Res.string.listening_previous_ayah else Res.string.listening_next_ayah),
    sceneColors(),
    step,
    height = StepHeight,
    enabled = enabled,
) {
    Icon(
        painterResource(if (previous) Res.drawable.ic_previous_ayah else Res.drawable.ic_next_ayah),
        null,
        Modifier.size(30.dp).mirroredInRtl(),
    )
}

/** What the recitation is set to. A button turns golden while its setting is at work. */
@Composable
private fun Settings(
    state: ListeningState,
    open: (ListeningSheet) -> Unit,
) {
    ActionGroup(
        listOf(
            GroupAction(
                stringResource(Res.string.listening_timer),
                sceneColors(state.timer != SleepTimer.OFF),
                { open(ListeningSheet.TIMER) },
                state = stringResource(state.timer.label),
            ) { Icon(painterResource(Res.drawable.ic_moon), null) },
            GroupAction(
                stringResource(Res.string.listening_speed),
                sceneColors(state.speed != NORMAL_SPEED),
                { open(ListeningSheet.VOICE) },
                state = speedLabel(state.speed),
            ) { SpeedText(state.speed, 18.sp, limit = 30.dp) },
            GroupAction(
                stringResource(Res.string.listening_downloads),
                sceneColors(state.downloads.values.any { it.active }),
                { open(ListeningSheet.DOWNLOADS) },
            ) { Icon(painterResource(Res.drawable.ic_download_recitation), null) },
        ),
        Modifier.widthIn(max = GroupWidth).padding(horizontal = 24.dp, vertical = 8.dp),
    )
}

/** Buttons over the scene are panes of its own light, not surfaces of the app's theme. */
@Composable
internal fun sceneColors(active: Boolean = false): IconButtonColors =
    if (active) {
        IconButtonDefaults.filledIconButtonColors(Gold, DeepInk)
    } else {
        IconButtonDefaults.filledIconButtonColors(
            Pearl.copy(alpha = PANE),
            Pearl,
            Pearl.copy(alpha = PANE / 2),
            Pearl.copy(alpha = 0.32f),
        )
    }

private const val PANE = 0.16f
private const val PLAY_SHARE = 1.7f
private val PlayHeight = 80.dp
private val StepHeight = 64.dp
private val GroupWidth = 420.dp

/** The same step in the small player of the reader. */
@Composable
internal fun StepButton(
    previous: Boolean,
    enabled: Boolean,
    step: () -> Unit,
    tint: Color,
) {
    val haptics = LocalHapticFeedback.current
    IconButton(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            step()
        },
        enabled = enabled,
        shapes = IconButtonDefaults.shapes(),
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
