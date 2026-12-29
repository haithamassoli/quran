package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.components.ButtonLabel
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.components.WavySliderTrack
import com.haithamassoli.aywabayan.ui.designsystem.components.largeText
import com.haithamassoli.aywabayan.ui.designsystem.components.morphingShapes
import com.haithamassoli.aywabayan.ui.designsystem.components.tonalColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_download_recitation
import com.haithamassoli.aywabayan.ui.resources.ic_pause
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.recording_delete
import com.haithamassoli.aywabayan.ui.resources.recording_delete_back
import com.haithamassoli.aywabayan.ui.resources.recording_delete_text
import com.haithamassoli.aywabayan.ui.resources.recording_delete_title
import com.haithamassoli.aywabayan.ui.resources.recording_kept
import com.haithamassoli.aywabayan.ui.resources.recording_pause
import com.haithamassoli.aywabayan.ui.resources.recording_play
import com.haithamassoli.aywabayan.ui.resources.recording_position
import com.haithamassoli.aywabayan.ui.resources.recording_progress
import com.haithamassoli.aywabayan.ui.resources.recording_save
import com.haithamassoli.aywabayan.ui.resources.recording_save_failed
import com.haithamassoli.aywabayan.ui.resources.recording_saved
import com.haithamassoli.aywabayan.ui.resources.recording_saved_short
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/**
 * Plays the recording of a take, a short local file, so nothing here loads or buffers once it is open: the row asks for
 * the position while it plays. Times are in milliseconds.
 */
internal interface TakePlayer {
    /** 0 or less for a file that does not play. */
    val duration: Long
    val position: Long
    val playing: Boolean

    /** From the start again once the end was reached. */
    fun play()

    fun pause()

    fun seek(position: Long)

    fun release()
}

/**
 * Opens the recording at a path, called on the main thread. What takes long, reading the file and setting up its
 * decoder, holds nothing up there; Android still wants its player made and given the file on that thread. Cancelled
 * meanwhile, it leaves nothing open.
 */
internal typealias TakeOpener = suspend (path: String) -> TakePlayer

@Composable
internal expect fun rememberTakeOpener(): TakeOpener

/**
 * The player of the recording at [path], `null` until it is open: the first frame of the review does not wait for it.
 * Released when it leaves the composition.
 */
@Composable
internal fun rememberTakePlayer(
    path: String,
    open: TakeOpener,
): TakePlayer? {
    val currentOpen by rememberUpdatedState(open)
    var player by remember(path) { mutableStateOf<TakePlayer?>(null) }
    LaunchedEffect(path) {
        val opened = currentOpen(path)
        player = opened
        try {
            awaitCancellation()
        } finally {
            opened.release()
        }
    }
    return player
}

/** Copies the file to where the reader chooses. `null` when they chose nowhere, `false` when it could not be copied. */
internal typealias TakeSaver = suspend (path: String, fileName: String) -> Boolean?

@Composable
internal expect fun rememberTakeSaver(): TakeSaver

/**
 * What the reader does with the recording. The review keeps it, not its player card: that one is a row of a list, and
 * the voice must go on, and a file still be saved, while the reader scrolls down to the notes.
 *
 * @param player `null` while the recording is opened, for a moment as the review comes. Its card has its place by then,
 *   so that the notes do not move, and closing the review asks about the voice as it does later.
 */
@Stable
internal class TakePlayback(
    private val player: TakePlayer?,
    private val recording: TakeRecording,
    private val saver: TakeSaver,
    private val scope: CoroutineScope,
) {
    val ready = player != null
    val length = player?.duration ?: 0

    /** The file was opened and does not play: the review is one without a voice. */
    val silent = ready && length <= 0L
    val slider = SliderState(0f, 0, 0f..length.coerceAtLeast(1).toFloat())
    var dragging by mutableStateOf(false)
        private set
    var playing by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set

    /** `false` when the last attempt failed, `null` before the first. */
    var saved by mutableStateOf<Boolean?>(null)
        private set

    fun toggle() {
        if (playing) pause() else player?.play()
        playing = player?.playing == true
    }

    fun pause() {
        player?.pause()
        playing = false
    }

    fun drag(position: Float) {
        dragging = true
        slider.value = position
    }

    fun drop() {
        player?.seek(slider.value.toLong())
        dragging = false
    }

    /** Moves the slider while it plays. The player also stops by itself: at the end, for a call, without headphones. */
    suspend fun follow() {
        if (player == null) return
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
    val player = rememberTakePlayer(recording.path, rememberTakeOpener())
    val saver = rememberTakeSaver()
    val scope = rememberCoroutineScope()
    val playback = remember(player, saver) { TakePlayback(player, recording, saver, scope) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { playback.pause() }
    LaunchedEffect(playback, playback.playing) { playback.follow() }
    return playback
}

/** The reader's own voice in the review: heard here, and gone with it unless they save it. */
@Composable
internal fun TakePlayerCard(
    playback: TakePlayback,
    modifier: Modifier = Modifier,
) {
    RoundCard(modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayTake(playback)
            TakePosition(playback, Modifier.weight(1f))
        }
        // The button goes under the words where the text is too large for both.
        val beside = !largeText
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(
                    when (playback.saved) {
                        null -> Res.string.recording_kept
                        true -> Res.string.recording_saved
                        false -> Res.string.recording_save_failed
                    },
                ),
                (if (beside) Modifier.weight(1f) else Modifier.fillMaxWidth())
                    .semantics { liveRegion = LiveRegionMode.Polite },
                color = AyWaBayanThemeTokens.colors.secondaryText,
                style = MaterialTheme.typography.bodyMedium,
            )
            val saved = playback.saved == true
            FilledTonalButton(
                onClick = playback::save,
                enabled = playback.ready && !playback.saving && !saved,
                shapes = ButtonDefaults.shapes(),
                colors = tonalColors(),
            ) {
                ButtonLabel(
                    if (saved) Res.drawable.ic_check else Res.drawable.ic_download_recitation,
                    stringResource(if (saved) Res.string.recording_saved_short else Res.string.recording_save),
                )
            }
        }
    }
}

/** Round while it rests and squarer while it plays, as the play button of the listening screen. */
@Composable
private fun PlayTake(playback: TakePlayback) {
    val presses = remember { MutableInteractionSource() }
    FilledIconButton(
        onClick = playback::toggle,
        shapes = morphingShapes(playback.playing, PlaySize, presses),
        modifier = Modifier.size(PlaySize),
        enabled = playback.ready,
        interactionSource = presses,
    ) {
        Icon(
            painterResource(if (playback.playing) Res.drawable.ic_pause else Res.drawable.ic_study_play),
            stringResource(if (playback.playing) Res.string.recording_pause else Res.string.recording_play),
            Modifier.size(28.dp),
        )
    }
}

/** Closing the review deletes the voice, and a sheet is easily pulled down by accident: asked before the first is lost. */
@Composable
internal fun DeleteRecordingDialog(
    back: () -> Unit,
    delete: () -> Unit,
) {
    AppDialog(
        textContentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = back,
        title = { Text(stringResource(Res.string.recording_delete_title)) },
        text = { Text(stringResource(Res.string.recording_delete_text)) },
        confirmButton = {
            TextButton(
                onClick = delete,
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(Res.string.recording_delete)) }
        },
        dismissButton = {
            TextButton(onClick = back, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.recording_delete_back))
            }
        },
    )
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
            enabled = playback.ready,
            modifier =
                Modifier.semantics {
                    contentDescription = label
                    stateDescription = progress
                },
            track = {
                WavySliderTrack(
                    it,
                    MaterialTheme.colorScheme.primary,
                    AyWaBayanThemeTokens.colors.sliderTrack,
                    waving = playback.playing && !playback.dragging,
                )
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

private val PlaySize = 60.dp
private const val TICK_MILLIS = 200L
private const val SECOND_MILLIS = 1000
private const val MINUTE = 60
