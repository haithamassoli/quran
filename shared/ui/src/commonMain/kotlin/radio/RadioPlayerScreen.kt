package com.haithamassoli.aywabayan.ui.radio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.components.ActionGroup
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupAction
import com.haithamassoli.aywabayan.ui.designsystem.components.ModalSheet
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetTitle
import com.haithamassoli.aywabayan.ui.designsystem.components.WavySliderTrack
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.listening.ChoiceGrid
import com.haithamassoli.aywabayan.ui.listening.Equalizer
import com.haithamassoli.aywabayan.ui.listening.GroupWidth
import com.haithamassoli.aywabayan.ui.listening.ListeningArrangement
import com.haithamassoli.aywabayan.ui.listening.NamedChoice
import com.haithamassoli.aywabayan.ui.listening.SleepTimer
import com.haithamassoli.aywabayan.ui.listening.contentOrigin
import com.haithamassoli.aywabayan.ui.listening.label
import com.haithamassoli.aywabayan.ui.listening.listeningArrangement
import com.haithamassoli.aywabayan.ui.listening.minutesLeft
import com.haithamassoli.aywabayan.ui.listening.rememberRemainingMinutes
import com.haithamassoli.aywabayan.ui.listening.sceneButtonColors
import com.haithamassoli.aywabayan.ui.listening.sceneColors
import com.haithamassoli.aywabayan.ui.reader.KeepScreenAwake
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_moon
import com.haithamassoli.aywabayan.ui.resources.ic_next_ayah
import com.haithamassoli.aywabayan.ui.resources.ic_previous_ayah
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.ic_star_outline
import com.haithamassoli.aywabayan.ui.resources.listen_pause
import com.haithamassoli.aywabayan.ui.resources.listening_next
import com.haithamassoli.aywabayan.ui.resources.listening_previous
import com.haithamassoli.aywabayan.ui.resources.listening_timer
import com.haithamassoli.aywabayan.ui.resources.listening_timer_minutes
import com.haithamassoli.aywabayan.ui.resources.listening_timer_remaining
import com.haithamassoli.aywabayan.ui.resources.listening_timer_short
import com.haithamassoli.aywabayan.ui.resources.radio_place
import com.haithamassoli.aywabayan.ui.resources.radio_place_of
import com.haithamassoli.aywabayan.ui.resources.radio_play
import com.haithamassoli.aywabayan.ui.resources.radio_star
import com.haithamassoli.aywabayan.ui.resources.radio_starred
import com.haithamassoli.aywabayan.ui.resources.radio_timer_continues
import com.haithamassoli.aywabayan.ui.resources.radio_timer_detail
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit

/**
 * What is heard, filling the screen: its cover or its picture, and what plays it, beside each other on a phone on its
 * side and on an open fold.
 *
 * A picture stops when nobody can see it, as this is the only screen that has it: behind another one, or with the phone
 * locked, it would be fetched and decoded for nothing. A station goes on.
 */
@Composable
internal fun RadioPlayerScreen(back: () -> Unit) {
    val controller = koinInject<RadioController>()
    val state by controller.state.collectAsStateWithLifecycle()
    var timing by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { controller.leavePicture() }
    DisposableEffect(controller) { onDispose { controller.leavePicture() } }
    val shape = LocalWindowShape.current
    val origin = contentOrigin(0.dp)
    RadioScene(state.program.section.palette) {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(sceneFloor())) {
            val pieces =
                RadioPieces(
                    header = {
                        RadioHeader(
                            stringResource(state.program.section.label),
                            back,
                            Modifier.padding(horizontal = 12.dp),
                        )
                    },
                    stage = { RadioStage(state, controller, it) },
                    controls = { RadioControls(state, controller, { timing = true }, it) },
                )
            val arrangement = listeningArrangement(shape, DpRect(origin, DpSize(maxWidth, maxHeight)))
            Arranged(pieces, arrangement, maxWidth, maxHeight)
        }
        if (timing) TimerSheet(state, controller) { timing = false }
    }
}

private class RadioPieces(
    val header: @Composable () -> Unit,
    val stage: @Composable (Modifier) -> Unit,
    val controls: @Composable (Modifier) -> Unit,
)

/** Where the listening mode has its ayah, its header and its controls ([ListeningArrangement]). */
@Composable
private fun BoxScope.Arranged(
    pieces: RadioPieces,
    arrangement: ListeningArrangement,
    width: Dp,
    height: Dp,
) {
    val scroll = rememberScrollState()
    when (arrangement) {
        is ListeningArrangement.Sideways -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    pieces.header()
                    pieces.stage(Modifier.weight(1f).fillMaxWidth())
                }
                pieces.controls(Modifier.weight(1f).verticalScroll(scroll))
            }
        }

        is ListeningArrangement.Panes -> {
            pieces.stage(
                Modifier.align(AbsoluteAlignment.CenterLeft).width(arrangement.stageEnd).fillMaxHeight(),
            )
            Column(
                Modifier.align(AbsoluteAlignment.TopRight).width(width - arrangement.controlsStart).fillMaxHeight(),
            ) {
                pieces.header()
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    pieces.controls(Modifier.verticalScroll(scroll))
                }
            }
        }

        is ListeningArrangement.Stacked -> {
            Column(Modifier.align(Alignment.TopCenter).height(arrangement.stageEnd.coerceAtLeast(0.dp))) {
                pieces.header()
                pieces.stage(Modifier.weight(1f).fillMaxWidth())
            }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .height((height - arrangement.controlsStart).coerceAtLeast(0.dp)),
                contentAlignment = Alignment.Center,
            ) { pieces.controls(Modifier.verticalScroll(scroll)) }
        }

        is ListeningArrangement.Single -> {
            Column {
                pieces.header()
                pieces.stage(Modifier.weight(1f).fillMaxWidth())
                // In half of a split screen, or with large text, they scroll rather than push the picture out.
                val room = (height - StageRoom).coerceAtLeast(height * LEAST_CONTROLS)
                pieces.controls(Modifier.heightIn(max = room).verticalScroll(scroll))
            }
        }
    }
}

/** The picture of a channel or a video as large as it fits, and of everything else its cover. */
@Composable
private fun RadioStage(
    state: RadioState,
    controller: RadioController,
    modifier: Modifier = Modifier,
) {
    Box(modifier.padding(12.dp), contentAlignment = Alignment.Center) {
        if (state.pictured) {
            if (state.playing) KeepScreenAwake()
            controller.Picture(Modifier.aspectRatio(state.ratio ?: WIDE))
        } else {
            RadioArtwork(
                state.program.section,
                Modifier
                    .widthIn(max = CoverSize)
                    .aspectRatio(1f)
                    .clip(MaterialShapes.Cookie9Sided.toShape()),
            )
        }
    }
}

@Composable
private fun RadioControls(
    state: RadioState,
    controller: RadioController,
    openTimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val low = LocalWindowShape.current.sideways
    Column(
        modifier.fillMaxWidth().padding(bottom = if (low) 8.dp else 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (low) 12.dp else 20.dp),
    ) {
        NowHeard(state)
        if (!state.program.media.live) PlaceSlider(state, controller)
        Transport(state, controller)
        Row(
            Modifier.widthIn(max = GroupWidth).padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val minutes = rememberRemainingMinutes(state.timer, controller::remainingMinutes)
            val timed = state.timer != SleepTimer.OFF
            RadioTile(
                Res.drawable.ic_moon,
                if (timed) {
                    stringResource(Res.string.listening_timer_remaining, minutes.toArabicIndicDigits())
                } else {
                    stringResource(Res.string.listening_timer_short)
                },
                active = timed,
                description = if (timed) minutesLeft(minutes) else stringResource(Res.string.listening_timer),
                onClick = openTimer,
            )
            val starred = state.program.id in state.favorites
            RadioTile(
                if (starred) Res.drawable.ic_star else Res.drawable.ic_star_outline,
                stringResource(if (starred) Res.string.radio_starred else Res.string.radio_star),
                active = starred,
                onClick = { controller.toggleFavorite(state.program) },
            )
        }
    }
}

@Composable
private fun NowHeard(state: RadioState) {
    Column(
        Modifier.widthIn(max = GroupWidth).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            state.program.name,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMediumEmphasized,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // A picture shows by itself that it goes on.
            if (state.heard && !state.program.media.picture) Equalizer(MaterialTheme.colorScheme.primary)
            Text(
                state.line(),
                Modifier.semantics { if (state.failure != null) liveRegion = LiveRegionMode.Polite },
                color = Pearl.copy(alpha = SECOND_LINE),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** The one before and after in the section, on either side of the button this screen is for. */
@Composable
private fun Transport(
    state: RadioState,
    controller: RadioController,
) {
    val haptics = LocalHapticFeedback.current
    val palette = state.program.section.palette
    ActionGroup(
        listOf(
            step(previous = true, controller.hasPrevious) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                controller.previous()
            },
            GroupAction(
                label =
                    if (state.playing) {
                        stringResource(Res.string.listen_pause)
                    } else {
                        stringResource(Res.string.radio_play, state.program.name)
                    },
                colors = IconButtonDefaults.filledIconButtonColors(palette.accent, palette.base),
                onClick = {
                    haptics.toggled(state.playing)
                    controller.toggle()
                },
                height = PlayHeight,
                share = PLAY_SHARE,
                squarer = state.playing,
            ) { PlaySign(state, palette, PlayHeight, label = null) },
            step(previous = false, controller.hasNext) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                controller.next()
            },
        ),
        Modifier.widthIn(max = GroupWidth).padding(horizontal = 24.dp),
    )
}

@Composable
private fun step(
    previous: Boolean,
    enabled: Boolean,
    go: () -> Unit,
) = GroupAction(
    stringResource(if (previous) Res.string.listening_previous else Res.string.listening_next),
    sceneColors(),
    go,
    height = StepHeight,
    enabled = enabled,
) {
    Icon(
        painterResource(if (previous) Res.drawable.ic_previous_ayah else Res.drawable.ic_next_ayah),
        null,
        Modifier.size(30.dp).mirroredInRtl(),
    )
}

/**
 * Where a recording or a video is, which is asked for once a second and only while it can be seen to move. A drag
 * previews the place, and letting go goes there.
 */
@Composable
private fun PlaceSlider(
    state: RadioState,
    controller: RadioController,
) {
    val id = state.program.id
    val slider = remember(id) { SliderState(0f, 0, 0f..1f) }
    var length by remember(id) { mutableStateOf<Duration?>(null) }
    var dragging by remember(id) { mutableStateOf(false) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(id, state.heard, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            do {
                val whole = controller.length() ?: length
                length = whole
                if (whole != null && !dragging) slider.value = (controller.place() / whole).toFloat().coerceIn(0f, 1f)
                delay(1.seconds)
            } while (state.heard)
        }
    }
    val whole = length ?: Duration.ZERO
    val place = (whole * slider.value.toDouble()).clock()
    val label = stringResource(Res.string.radio_place)
    val spoken = stringResource(Res.string.radio_place_of, place, whole.clock())
    Column(Modifier.widthIn(max = GroupWidth).fillMaxWidth().padding(horizontal = 24.dp)) {
        Slider(
            state = slider,
            enabled = length != null,
            onValueChange = {
                dragging = true
                slider.value = it
            },
            onValueChangeFinished = {
                if (dragging) controller.seekTo(whole * slider.value.toDouble())
                dragging = false
            },
            modifier =
                Modifier.fillMaxWidth().semantics {
                    contentDescription = label
                    stateDescription = spoken
                },
            colors = SliderDefaults.colors(thumbColor = Pearl),
            track = {
                val heard = MaterialTheme.colorScheme.primary
                WavySliderTrack(it, heard, Color.White.copy(alpha = UNHEARD), waving = state.heard && !dragging)
            },
        )
        // The slider says both already.
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(place, style = MaterialTheme.typography.labelLargeEmphasized)
            if (length != null) Text(whole.clock(), style = MaterialTheme.typography.labelLargeEmphasized)
        }
    }
}

/** «١٢:٠٥», with the hours only where there are some. */
internal fun Duration.clock(): String {
    val all = toLong(DurationUnit.SECONDS)
    val parts = listOf(all / HOUR, all / MINUTE % MINUTE, all % MINUTE).let { if (it[0] == 0L) it.drop(1) else it }
    return parts
        .mapIndexed { index, part -> part.toInt().toArabicIndicDigits().padStart(if (index == 0) 1 else 2, '٠') }
        .joinToString(":")
}

@Composable
private fun RowScope.RadioTile(
    icon: DrawableResource,
    label: String,
    active: Boolean,
    description: String = label,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        shapes = ButtonShapes(RoundedCornerShape(20.dp), RoundedCornerShape(12.dp)),
        modifier =
            Modifier.weight(1f).heightIn(min = 56.dp).semantics { contentDescription = description },
        colors = sceneButtonColors(active),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Row(
            Modifier.clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(icon), null, Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.labelLargeEmphasized, textAlign = TextAlign.Center)
        }
    }
}

/** When the sound stops by itself: by the minutes, as a station has no end to wait for. */
@Composable
private fun TimerSheet(
    state: RadioState,
    controller: RadioController,
    dismiss: () -> Unit,
) {
    ModalSheet(
        onDismiss = dismiss,
        containerColor = AyWaBayanThemeTokens.colors.groupedBackground,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = AyWaBayanThemeTokens.colors.dialogScrim,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SheetTitle(stringResource(Res.string.listening_timer))
            Text(stringResource(Res.string.radio_timer_detail), style = MaterialTheme.typography.bodyMedium)
            ChoiceGrid(
                timers,
                state.timer,
                columns = 2,
                choose = {
                    controller.setTimer(it)
                    dismiss()
                },
                minHeight = 72.dp,
                reselectable = true,
            ) {
                val note =
                    if (it == SleepTimer.OFF) {
                        stringResource(Res.string.radio_timer_continues)
                    } else {
                        stringResource(Res.string.listening_timer_minutes, it.minutes.toArabicIndicDigits())
                    }
                NamedChoice(stringResource(it.label), note)
            }
        }
    }
}

private val timers = listOf(SleepTimer.MINUTES_15, SleepTimer.MINUTES_30, SleepTimer.MINUTES_60, SleepTimer.OFF)

/** The shape of a channel and of most videos, until the picture tells its own. */
private const val WIDE = 16 / 9f
private const val PLAY_SHARE = 1.7f
private const val UNHEARD = 0.24f
private const val MINUTE = 60
private const val HOUR = 3600
private val CoverSize = 360.dp
private val PlayHeight = 88.dp
private val StepHeight = 72.dp

/** The header and the least of a picture, over the controls. */
private val StageRoom = 200.dp
private const val LEAST_CONTROLS = 0.45f
