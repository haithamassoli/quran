package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.haithamassoli.aywabayan.core.listening.ListeningShuffle
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.SurahPalette
import com.haithamassoli.aywabayan.ui.designsystem.components.ActionGroup
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupAction
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_download_recitation
import com.haithamassoli.aywabayan.ui.resources.ic_moon
import com.haithamassoli.aywabayan.ui.resources.ic_next_ayah
import com.haithamassoli.aywabayan.ui.resources.ic_palette
import com.haithamassoli.aywabayan.ui.resources.ic_pause
import com.haithamassoli.aywabayan.ui.resources.ic_previous_ayah
import com.haithamassoli.aywabayan.ui.resources.ic_repeat
import com.haithamassoli.aywabayan.ui.resources.ic_shuffle
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.listen_pause
import com.haithamassoli.aywabayan.ui.resources.listening_background_short
import com.haithamassoli.aywabayan.ui.resources.listening_download_percent
import com.haithamassoli.aywabayan.ui.resources.listening_downloads_short
import com.haithamassoli.aywabayan.ui.resources.listening_next_ayah
import com.haithamassoli.aywabayan.ui.resources.listening_play
import com.haithamassoli.aywabayan.ui.resources.listening_previous_ayah
import com.haithamassoli.aywabayan.ui.resources.listening_shuffle
import com.haithamassoli.aywabayan.ui.resources.listening_timer
import com.haithamassoli.aywabayan.ui.resources.listening_timer_ending
import com.haithamassoli.aywabayan.ui.resources.listening_timer_ending_spoken
import com.haithamassoli.aywabayan.ui.resources.listening_timer_excerpt
import com.haithamassoli.aywabayan.ui.resources.listening_timer_excerpt_spoken
import com.haithamassoli.aywabayan.ui.resources.listening_timer_running
import com.haithamassoli.aywabayan.ui.resources.listening_timer_short
import com.haithamassoli.aywabayan.ui.resources.listening_timer_surah
import com.haithamassoli.aywabayan.ui.resources.listening_timer_surah_spoken
import com.haithamassoli.aywabayan.ui.resources.pack_retry
import com.haithamassoli.aywabayan.ui.resources.repeat
import com.haithamassoli.aywabayan.ui.resources.repeat_short
import com.haithamassoli.aywabayan.ui.resources.study_audio_failed
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.seconds

/**
 * From what is heard (the voice, then where in the surah) to what plays it, then what it is set to. A pane of its own
 * has the room for a [large] transport. Out of sight ([seen] false) nothing in them moves, and [covered] by a sheet the
 * wave of the slider is still.
 *
 * While a passage to repeat is chosen in the [picker], the ayahs of the surah take the place of the slider, and what
 * has nothing to do with the choice makes room for it. The ayah stays in view and the voice goes on.
 *
 * @param asked the reader moved the voice from here: the ayahs go along, also when they were scrolled away.
 */
@Composable
internal fun ListeningControls(
    state: ListeningState,
    controller: ListeningController,
    open: (ListeningSheet) -> Unit,
    picker: RepeatPicker,
    modifier: Modifier = Modifier,
    dial: Boolean = true,
    large: Boolean = false,
    seen: Boolean = true,
    covered: Boolean = false,
    asked: () -> Unit = {},
) {
    Column(
        modifier.padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (state.failed) {
            Text(
                stringResource(Res.string.study_audio_failed),
                Modifier.clickable { controller.toggle() }.padding(horizontal = 14.dp),
                color = Pearl,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        // The surah's accent marks what plays it and how far it has come, as its artwork's lines do.
        val palette = animatedPalette(state.key.surah)
        val size = if (large) TransportSize.LARGE else TransportSize.REGULAR
        val draft = picker.draft?.takeIf { state.excerpt == null }
        if (draft != null) {
            RepeatPassage(draft, state.key) { picker.draft = it }
            Transport(state, controller, palette, size, seen, asked)
            RepeatChoices(draft, picker, controller, asked)
            return@Column
        }
        ReciterCard(state, open)
        val seek = { place: Int ->
            controller.seek(place)
            asked()
        }
        AyahSlider(state, seen && state.heard, palette.accent, seek, covered)
        Transport(state, controller, palette, size, seen, asked)
        SceneActions(state, controller, open) { picker.draft = RepeatDraft.of(state) }
        if (dial) {
            val excerpt = state.excerpt?.excerpt
            if (excerpt == null) {
                SurahDial(state.reciter.surahs, state.key.surah, controller::selectSurah)
            } else {
                ExcerptDial(excerpt, controller::playExcerpt)
            }
        }
    }
}

/** The recitation is what this screen is for: its button is the largest, and changes shape while it plays. */
@Composable
private fun Transport(
    state: ListeningState,
    controller: ListeningController,
    palette: SurahPalette,
    size: TransportSize,
    seen: Boolean,
    asked: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val step = { previous: Boolean ->
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        if (previous) controller.previousAyah() else controller.nextAyah()
        asked()
    }
    ActionGroup(
        listOf(
            stepAction(previous = true, enabled = state.place > state.reach.first, size) { step(true) },
            GroupAction(
                label =
                    stringResource(
                        when {
                            state.playing -> Res.string.listen_pause
                            state.failed -> Res.string.pack_retry
                            else -> Res.string.listening_play
                        },
                    ),
                colors = IconButtonDefaults.filledIconButtonColors(palette.accent, palette.base),
                onClick = {
                    haptics.playbackToggled(state)
                    controller.toggle()
                },
                height = size.play,
                share = PLAY_SHARE,
                squarer = state.playing,
            ) {
                // An ayah with a file of its own loads for a moment. At rest nobody sees this turn, and it would be
                // built in the very frame the ayah arrives in: on iOS with all of its shapes, each time.
                if (state.loading && seen) {
                    LoadingIndicator(Modifier.size(size.loading), palette.base.copy(alpha = 0.22f))
                }
                Icon(
                    painterResource(if (state.playing) Res.drawable.ic_pause else Res.drawable.ic_study_play),
                    null,
                    Modifier.size(size.playIcon),
                )
            },
            stepAction(
                previous = false,
                enabled = state.place < state.reach.last,
                size,
            ) { step(false) },
        ),
        Modifier.widthIn(max = GroupWidth).padding(horizontal = 24.dp),
    )
}

@Composable
private fun stepAction(
    previous: Boolean,
    enabled: Boolean,
    size: TransportSize,
    step: () -> Unit,
) = GroupAction(
    stringResource(if (previous) Res.string.listening_previous_ayah else Res.string.listening_next_ayah),
    sceneColors(),
    step,
    height = size.step,
    enabled = enabled,
) {
    Icon(
        painterResource(if (previous) Res.drawable.ic_previous_ayah else Res.drawable.ic_next_ayah),
        null,
        Modifier.size(size.stepIcon).mirroredInRtl(),
    )
}

/** The phone's transport, and a larger one for a pane that has nothing else to share its height with. */
private enum class TransportSize(
    val play: Dp,
    val step: Dp,
    val playIcon: Dp,
    val stepIcon: Dp,
    val loading: Dp,
) {
    REGULAR(play = 88.dp, step = 72.dp, playIcon = 40.dp, stepIcon = 30.dp, loading = 64.dp),
    LARGE(play = 104.dp, step = 84.dp, playIcon = 48.dp, stepIcon = 34.dp, loading = 76.dp),
}

/**
 * What the recitation is set to, each named under its icon. A button turns golden while its setting is at work, and
 * its words change with it, so the colour is never the only sign.
 */
@Composable
private fun SceneActions(
    state: ListeningState,
    controller: ListeningController,
    open: (ListeningSheet) -> Unit,
    pickRepeat: () -> Unit,
) {
    val tiles = sceneSettings(state, controller)
    BoxWithConstraints(Modifier.widthIn(max = GroupWidth).fillMaxWidth().padding(horizontal = 24.dp)) {
        // Five tiles name themselves in smaller letters where a phone is narrow. With large text a word would break even
        // so: more rows then, and in pairs each about half as high.
        val word = LongWord * LocalDensity.current.fontScale
        val room = { columns: Int -> (maxWidth - TileGap * (columns - 1)) / columns - TilePadding * 2 }
        val small = room(tiles.size) < word
        val columns =
            when {
                room(tiles.size) >= word * SMALL_LABEL -> tiles.size
                tiles.size > FEW_TILES && room(FEW_TILES) >= word -> FEW_TILES
                else -> 2
            }
        Column(verticalArrangement = Arrangement.spacedBy(TileGap)) {
            tiles.chunked(columns).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(TileGap)) {
                    row.forEach {
                        SceneTile(it, wide = columns == 2, small = small && columns == tiles.size) {
                            if (it.sheet == null) pickRepeat() else open(it.sheet)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun sceneSettings(
    state: ListeningState,
    controller: ListeningController,
): List<SceneSetting> {
    val downloading =
        state.downloads.values
            .firstOrNull { it.active }
            ?.source() as? VoiceSource.Downloading
    val shuffled = state.shuffle != ListeningShuffle.OFF
    val timer = timerLabels(state, controller)
    // An excerpt is neither drawn by lot nor kept on the device.
    val surah = state.excerpt == null
    return listOfNotNull(
        SceneSetting(
            Res.drawable.ic_repeat,
            state.repeat?.let { repeatTally(it) } ?: stringResource(Res.string.repeat_short),
            active = state.repeat != null,
            sheet = null,
            description =
                listOfNotNull(stringResource(Res.string.repeat), state.repeat?.let { repeatSpoken(it) })
                    .joinToString("، "),
        ).takeIf { surah },
        SceneSetting(
            Res.drawable.ic_shuffle,
            stringResource(if (shuffled) state.shuffle.label else Res.string.listening_shuffle),
            active = shuffled,
            sheet = ListeningSheet.SHUFFLE,
            directional = true,
        ).takeIf { surah },
        SceneSetting(
            Res.drawable.ic_moon,
            timer.shown,
            active = state.timer != SleepTimer.OFF,
            sheet = ListeningSheet.TIMER,
            description = timer.spoken,
        ),
        SceneSetting(
            Res.drawable.ic_download_recitation,
            if (downloading == null) {
                stringResource(Res.string.listening_downloads_short)
            } else {
                stringResource(Res.string.listening_download_percent, downloading.percent.toArabicIndicDigits())
            },
            active = downloading != null,
            sheet = ListeningSheet.DOWNLOADS,
        ).takeIf { surah },
        SceneSetting(
            Res.drawable.ic_palette,
            stringResource(Res.string.listening_background_short),
            active = false,
            sheet = ListeningSheet.BACKGROUND,
        ),
    )
}

/**
 * One of the tiles: [label] under its icon, and [description] what a screen reader says instead. Without a [sheet] it is
 * chosen in place ([RepeatPicker]).
 */
private class SceneSetting(
    val icon: DrawableResource,
    val label: String,
    val active: Boolean,
    val sheet: ListeningSheet?,
    val description: String = label,
    val directional: Boolean = false,
)

/** What the timer tile shows, short enough for the tile, and what a screen reader says in full words. */
private class TimerLabels(
    val shown: String,
    val spoken: String,
)

/**
 * «المؤقّت», or how long the running one has left: «مؤقّت · ٢٤ د», read out as «مؤقّت النوم، يتبقى ٢٤ دقيقة»
 * since a screen reader would say the abbreviation as a letter.
 */
@Composable
private fun timerLabels(
    state: ListeningState,
    controller: ListeningController,
): TimerLabels {
    val minutes = rememberRemainingMinutes(state.timer, controller::remainingMinutes)
    return when {
        state.timer == SleepTimer.OFF -> {
            TimerLabels(stringResource(Res.string.listening_timer_short), stringResource(Res.string.listening_timer))
        }

        state.timer == SleepTimer.END_SURAH -> {
            val excerpt = state.excerpt != null
            TimerLabels(
                stringResource(if (excerpt) Res.string.listening_timer_excerpt else Res.string.listening_timer_surah),
                stringResource(
                    if (excerpt) Res.string.listening_timer_excerpt_spoken else Res.string.listening_timer_surah_spoken,
                ),
            )
        }

        minutes == 0 -> {
            TimerLabels(
                stringResource(Res.string.listening_timer_ending),
                stringResource(Res.string.listening_timer_ending_spoken),
            )
        }

        else -> {
            TimerLabels(
                stringResource(Res.string.listening_timer_running, minutes.toArabicIndicDigits()),
                minutesLeft(minutes),
            )
        }
    }
}

/**
 * The minutes the timer has left, counted again every second while one with minutes is set and somebody can see them, and
 * 0 without one.
 */
@Composable
internal fun rememberRemainingMinutes(
    timer: SleepTimer,
    remaining: () -> Int?,
): Int {
    val left by rememberUpdatedState(remaining)
    val owner = LocalLifecycleOwner.current
    val minutes by produceState(remaining(), timer, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            value = left()
            while (timer.minutes > 0) {
                delay(1.seconds)
                value = left()
            }
        }
    }
    return minutes ?: 0
}

/** The icon is over the label, or before it in a [wide] tile. */
@Composable
private fun RowScope.SceneTile(
    setting: SceneSetting,
    wide: Boolean,
    small: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        shapes = ButtonShapes(RoundedCornerShape(20.dp), RoundedCornerShape(12.dp)),
        modifier =
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .heightIn(min = if (wide) WideTileHeight else TileHeight)
                .semantics { contentDescription = setting.description },
        colors = sceneButtonColors(setting.active),
        contentPadding = PaddingValues(horizontal = TilePadding, vertical = if (wide) 4.dp else 8.dp),
    ) {
        val icon = @Composable {
            val turned = if (setting.directional) Modifier.mirroredInRtl() else Modifier
            Icon(painterResource(setting.icon), null, Modifier.size(22.dp).then(turned))
        }
        val label = @Composable {
            Text(
                setting.label,
                style = MaterialTheme.typography.run { if (small) labelMediumEmphasized else labelLargeEmphasized },
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // The button says it in full words; the label would be read after them otherwise.
        val silent = Modifier.clearAndSetSemantics {}
        if (wide) {
            Row(
                silent,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                icon()
                label()
            }
        } else {
            Column(
                silent,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                icon()
                label()
            }
        }
    }
}

private const val PLAY_SHARE = 1.7f
private val TileHeight = 64.dp
private val WideTileHeight = 48.dp
private val TileGap = 6.dp
private val TilePadding = 3.dp

/** The most tiles in a row of large text. */
private const val FEW_TILES = 3

/** The small letters of a tile against the usual ones, 12 to 14 sp. */
private const val SMALL_LABEL = 0.86f

/** The longest word of a tile, «عشوائية», at the usual text size. */
private val LongWord = 56.dp

/** The controls keep to a phone's width on a tablet. */
internal val GroupWidth = 420.dp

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
