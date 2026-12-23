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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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

/** The reader's own voice in the review: heard here, and gone with it unless they save it. */
@Composable
internal fun TakePlayerCard(recording: TakeRecording) {
    val player = rememberTakePlayer(recording.path)
    val length = player.duration
    if (length <= 0) return
    var playing by remember(player) { mutableStateOf(false) }
    var position by remember(player) { mutableFloatStateOf(0f) }
    var dragging by remember(player) { mutableStateOf(false) }
    var saved by remember(recording) { mutableStateOf<Boolean?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        player.pause()
        playing = false
    }
    LaunchedEffect(player, playing) {
        while (playing) {
            if (!dragging) position = player.position.toFloat()
            playing = player.playing
            delay(TICK_MILLIS)
        }
        if (!dragging) position = player.position.toFloat()
    }
    val label = stringResource(Res.string.recording_position)
    val progress = stringResource(Res.string.recording_progress, clock(position.toLong()), clock(length))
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
                FilledIconButton(
                    onClick = {
                        if (playing) player.pause() else player.play()
                        playing = !playing
                    },
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        painterResource(if (playing) Res.drawable.ic_pause else Res.drawable.ic_study_play),
                        stringResource(if (playing) Res.string.recording_pause else Res.string.recording_play),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Slider(
                        value = position.coerceIn(0f, length.toFloat()),
                        onValueChange = {
                            dragging = true
                            position = it
                        },
                        onValueChangeFinished = {
                            player.seek(position.toLong())
                            dragging = false
                        },
                        valueRange = 0f..length.toFloat(),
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
                        for (time in listOf(position.toLong(), length)) {
                            Text(clock(time), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                SaveButton(recording) { saved = it }
            }
            Text(
                stringResource(
                    when (saved) {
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
private fun SaveButton(
    recording: TakeRecording,
    result: (Boolean) -> Unit,
) {
    val save = rememberTakeSaver()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    IconButton(
        onClick = {
            busy = true
            scope.launch {
                val day = Clock.System.todayIn(TimeZone.currentSystemDefault())
                save(recording.path, "tasmee-$day.m4a")?.let(result)
                busy = false
            }
        },
        enabled = !busy,
        shapes = IconButtonDefaults.shapes(),
    ) {
        Icon(painterResource(Res.drawable.ic_download_recitation), stringResource(Res.string.recording_save))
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
