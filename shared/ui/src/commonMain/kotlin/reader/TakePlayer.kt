package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_download_recitation
import com.haithamassoli.aywabayan.ui.resources.ic_pause
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.recording_kept
import com.haithamassoli.aywabayan.ui.resources.recording_pause
import com.haithamassoli.aywabayan.ui.resources.recording_play
import com.haithamassoli.aywabayan.ui.resources.recording_position
import com.haithamassoli.aywabayan.ui.resources.recording_progress
import com.haithamassoli.aywabayan.ui.resources.recording_save
import com.haithamassoli.aywabayan.ui.resources.recording_save_failed
import com.haithamassoli.aywabayan.ui.resources.recording_saved
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/**
 * Plays the recording of a take, a short local file, so nothing here loads or buffers: the row asks for the position
 * while it plays. Times are in milliseconds.
 */
internal interface TakePlayer {
    /** 0 for a file that does not play. */
    val duration: Long
    val position: Long
    val playing: Boolean

    /** From the start again once the end was reached. */
    fun play()

    fun pause()

    fun seek(position: Long)
}

/** Released when it leaves the composition. */
@Composable
internal expect fun rememberTakePlayer(path: String): TakePlayer

/** Copies the file to where the reader chooses. `null` when they chose nowhere, `false` when it could not be copied. */
internal typealias TakeSaver = suspend (path: String, fileName: String) -> Boolean?

@Composable
internal expect fun rememberTakeSaver(): TakeSaver

/**
 * What the reader does with the recording. The review keeps it, not its player card: that one is a row of a list, and
 * the voice must go on, and a file still be saved, while the reader scrolls down to the notes.
 */
@Stable
internal class TakePlayback(
    private val player: TakePlayer,
    private val recording: TakeRecording,
    private val saver: TakeSaver,
    private val scope: CoroutineScope,
) {
    val length = player.duration
    val slider = SliderState(0f, 0, 0f..length.coerceAtLeast(1).toFloat())
    private var dragging = false
    var playing by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set

    /** `false` when the last attempt failed, `null` before the first. */
    var saved by mutableStateOf<Boolean?>(null)
        private set

    fun toggle() {
        if (playing) pause() else player.play()
        playing = player.playing
    }

    fun pause() {
        player.pause()
        playing = false
    }

    fun drag(position: Float) {
        dragging = true
        slider.value = position
    }

    fun drop() {
        player.seek(slider.value.toLong())
        dragging = false
    }

    /** Moves the slider while it plays. The player also stops by itself: at the end, for a call, without headphones. */
    suspend fun follow() {
        while (playing) {
            if (!dragging) slider.value = player.position.toFloat()
            playing = player.playing
            delay(TICK_MILLIS)
        }
        if (!dragging) slider.value = player.position.toFloat()
    }

    fun save() {
        saving = true
        scope.launch {
            val day = Clock.System.todayIn(TimeZone.currentSystemDefault())
            saver(recording.path, "tasmee-$day.m4a")?.let { saved = it }
            saving = false
        }
    }
}

@Composable
internal fun rememberTakePlayback(recording: TakeRecording): TakePlayback {
    val player = rememberTakePlayer(recording.path)
    val saver = rememberTakeSaver()
    val scope = rememberCoroutineScope()
    val playback = remember(player, saver) { TakePlayback(player, recording, saver, scope) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { playback.pause() }
    LaunchedEffect(playback, playback.playing) { playback.follow() }
    return playback
}

/** The reader's own voice in the review: heard here, and gone with it unless they save it. */
@Composable
internal fun TakePlayerCard(playback: TakePlayback) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledIconButton(onClick = playback::toggle, shapes = IconButtonDefaults.shapes()) {
                    Icon(
                        painterResource(if (playback.playing) Res.drawable.ic_pause else Res.drawable.ic_study_play),
                        stringResource(if (playback.playing) Res.string.recording_pause else Res.string.recording_play),
                    )
                }
                TakePosition(playback, Modifier.weight(1f))
                IconButton(
                    onClick = playback::save,
                    enabled = !playback.saving,
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        painterResource(Res.drawable.ic_download_recitation),
                        stringResource(Res.string.recording_save),
                    )
                }
            }
            Text(
                stringResource(
                    when (playback.saved) {
                        null -> Res.string.recording_kept
                        true -> Res.string.recording_saved
                        false -> Res.string.recording_save_failed
                    },
                ),
                Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = AyWaBayanThemeTokens.colors.secondaryText,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun TakePosition(
    playback: TakePlayback,
    modifier: Modifier = Modifier,
) {
    val times = listOf(clock(playback.slider.value.toLong()), clock(playback.length))
    val label = stringResource(Res.string.recording_position)
    val progress = stringResource(Res.string.recording_progress, times.first(), times.last())
    Column(modifier) {
        Slider(
            state = playback.slider,
            onValueChange = playback::drag,
            onValueChangeFinished = playback::drop,
            modifier =
                Modifier.semantics {
                    contentDescription = label
                    stateDescription = progress
                },
        )
        // The slider says both times already.
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics {},
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            for (time in times) Text(time, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** «٢:٠٥». */
private fun clock(millis: Long): String {
    val seconds = millis / SECOND_MILLIS
    return "${seconds / MINUTE}:${(seconds % MINUTE).toString().padStart(2, '0')}".withArabicIndicDigits()
}

private const val TICK_MILLIS = 200L
private const val SECOND_MILLIS = 1000
private const val MINUTE = 60
