package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.listening.ListeningOptions
import com.haithamassoli.aywabayan.ui.listening.ListeningSheet
import com.haithamassoli.aywabayan.ui.listening.ListeningState
import com.haithamassoli.aywabayan.ui.listening.NORMAL_SPEED
import com.haithamassoli.aywabayan.ui.listening.SpeedText
import com.haithamassoli.aywabayan.ui.listening.StepButton
import com.haithamassoli.aywabayan.ui.listening.playbackToggled
import com.haithamassoli.aywabayan.ui.listening.speedLabel
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_expand
import com.haithamassoli.aywabayan.ui.resources.listen_pause
import com.haithamassoli.aywabayan.ui.resources.listening_mode
import com.haithamassoli.aywabayan.ui.resources.listening_play
import com.haithamassoli.aywabayan.ui.resources.listening_return
import com.haithamassoli.aywabayan.ui.resources.listening_stop
import com.haithamassoli.aywabayan.ui.resources.listening_voice
import com.haithamassoli.aywabayan.ui.resources.pack_retry
import com.haithamassoli.aywabayan.ui.resources.study_audio_failed
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The recitation over the mushaf. The page turns with it while the reader stays on the page being recited. Turning
 * away never stops it and it never pulls the reader back: the bar offers the way back instead. Wherever the voice and
 * the reader meet again, on the page the reader opened or the voice reached, the page follows once more.
 */
@Stable
internal class ReaderListening(
    private val controller: ListeningController,
    state: State<ListeningState>,
    following: MutableState<Boolean>,
) {
    val state by state
    private var following by following
    private var stepped = false

    /** The page of the recited ayah; null until it is looked up. */
    var page by mutableStateOf<Int?>(null)
        private set

    // The reader screen reads these two, not the whole state: a reciter's download, the sky or the speed change it
    // too, and would recompose the screen with each ayah downloaded.
    val ayah by derivedStateOf { this.state.key.takeIf { this.state.active } }

    val playing by derivedStateOf { this.state.playing }

    /** The reader is on another page than the voice. */
    val away get() = page != null && !following

    /** The recited ayah, drawn on its page as a selected one. */
    val selection: PageSelection?
        get() {
            val number = page ?: return null
            return ayah?.let { PageSelection(number, PageHit.Ayah(it)) }
        }

    fun listen(from: AyahKey) {
        following = true
        controller.playFrom(from)
    }

    /** The ayah before or after, which turns the page even while the recitation is paused. */
    fun step(forward: Boolean) {
        stepped = true
        if (forward) controller.nextAyah() else controller.previousAyah()
    }

    /** The controls of the recitation, for the foot of the page. */
    fun controls(
        navigateToPage: (Int) -> Unit,
        openListening: () -> Unit,
    ): (@Composable () -> Unit)? {
        if (ayah == null) return null
        val returnToAyah = {
            following = true
            page?.let(navigateToPage)
            Unit
        }
        return { ListeningBar(this, returnToAyah, openListening) }
    }

    fun close() = controller.close()

    fun pause() = controller.pause()

    /**
     * The recited ayah is on [page]. A paused recitation moves by itself only when a sleep timer ends it and goes back
     * to the start of the surah: the reader stays.
     *
     * @param shown whether that page is on screen: beside another one it is not the current page.
     * @return whether the reader goes along to it.
     */
    fun locate(
        page: Int?,
        shown: Boolean,
        follow: Boolean,
    ): Boolean {
        this.page = page
        val moves = follow && (playing || stepped)
        stepped = false
        following = page != null && (shown || (following && moves))
        return following && follow
    }

    fun onPageSettled(shows: (Int) -> Boolean) {
        page?.let { following = shows(it) }
    }
}

/**
 * @param follow false in the tafsir mode, where the reader studies at their own pace.
 * @param zoomed the text of the reading zoom shows ([ReadingZoom]).
 */
@Composable
internal fun rememberReaderListening(
    position: ReaderPosition,
    pages: ReaderPages,
    follow: Boolean,
    onJump: (Int) -> Unit,
    zoomed: Boolean = false,
): ReaderListening {
    val controller = koinInject<ListeningController>()
    val state = controller.state.collectAsStateWithLifecycle()
    val following = rememberSaveable { mutableStateOf(false) }
    val listening = remember(controller) { ReaderListening(controller, state, following) }
    val recordJump by rememberUpdatedState(onJump)
    // Two fingers that open the text of the other facing page leave the recited one, as a turn does: started before
    // the effect below, this keeps the new layout from turning straight back to the recitation.
    LaunchedEffect(position, zoomed) {
        if (zoomed) listening.onPageSettled { page -> position.shows(page - 1) }
    }
    LaunchedEffect(position, follow) {
        snapshotFlow { listening.ayah }.collect { ayah ->
            val page = ayah?.let { pages.pageOf(it) }
            val shown = page != null && position.shows(page - 1)
            if (listening.locate(page, shown, follow) && page != null) {
                // The next ayah waits for the turn to finish. A finger on the page ends the turn, and only the turn.
                launch { position.follow(page - 1) { recordJump(page) } }.join()
            }
        }
    }
    LaunchedEffect(position) {
        // The page a layout opens on is not a turn of the reader.
        snapshotFlow { position.settledPage }
            .drop(1)
            .collect { listening.onPageSettled { page -> position.shows(page - 1) } }
    }
    return listening
}

@Composable
internal fun ListeningBar(
    listening: ReaderListening,
    returnToAyah: () -> Unit,
    openListening: () -> Unit,
) {
    val controller = koinInject<ListeningController>()
    val state = listening.state
    var choosing by rememberSaveable { mutableStateOf(false) }
    val needed = LongReference * LocalDensity.current.fontScale
    // The bar's own width, not the window's: with rails or two panes it keeps to a part of the window
    // ([SessionRow]).
    BoxWithConstraints {
        // Where they do not all fit, the number of the ayah is worth more than the ⌃, and then than the step back.
        val room = maxWidth - AllButtons
        val allSteps = room >= needed
        val hint = room + (if (allSteps) 0.dp else StepBack) >= needed + ExpandHint
        ListeningBarRow(listening, allSteps, hint, returnToAyah, openListening) { choosing = true }
    }
    if (choosing) ListeningOptions(ListeningSheet.VOICE, state, controller) { choosing = false }
}

@Composable
private fun ListeningBarRow(
    listening: ReaderListening,
    allSteps: Boolean,
    hint: Boolean,
    returnToAyah: () -> Unit,
    openListening: () -> Unit,
    chooseSpeed: () -> Unit,
) {
    val controller = koinInject<ListeningController>()
    val state = listening.state
    val colors = AyWaBayanThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    SessionBar(listening::close, stringResource(Res.string.listening_stop)) {
        RecitedAyah(
            state,
            away = listening.away,
            returnToAyah,
            openListening,
            Modifier.weight(1f),
            hint = hint,
        )
        SpeedButton(state.speed, chooseSpeed)
        if (allSteps) {
            StepButton(previous = true, state.key.ayah > 1, { listening.step(forward = false) }, colors.tint)
        }
        SessionPlayButton(
            state.playing,
            stringResource(
                when {
                    state.playing -> Res.string.listen_pause
                    state.failed -> Res.string.pack_retry
                    else -> Res.string.listening_play
                },
            ),
            loading = state.loading,
        ) {
            haptics.playbackToggled(state)
            controller.toggle()
        }
        val last = state.key.ayah == state.key.surahInfo.ayahCount
        StepButton(previous = false, !last, { listening.step(forward = true) }, colors.tint)
    }
}

/** The buttons of the bar with its padding and their gaps, within the bar's width: what the ayah does not get. */
private val AllButtons = 238.dp
private val StepBack = 50.dp
private val ExpandHint = 20.dp

/** «آل عمران: ١٢٣» at the normal text size. */
private val LongReference = 82.dp

/** The pace of the voice. It opens the choice of both, and stands out while the reciter is not heard as recorded. */
@Composable
private fun SpeedButton(
    speed: Int,
    choose: () -> Unit,
) {
    val label = stringResource(Res.string.listening_voice)
    val pace = speedLabel(speed)
    val scheme = MaterialTheme.colorScheme
    val colors =
        if (speed == NORMAL_SPEED) {
            IconButtonDefaults.iconButtonColors(contentColor = AyWaBayanThemeTokens.colors.tint)
        } else {
            IconButtonDefaults.iconButtonColors(scheme.primaryContainer, scheme.onPrimaryContainer)
        }
    IconButton(
        onClick = choose,
        modifier =
            Modifier.semantics {
                contentDescription = label
                stateDescription = pace
            },
        colors = colors,
        shapes = IconButtonDefaults.shapes(),
    ) {
        SpeedText(speed)
    }
}

/**
 * The ayah over its reciter. A tap opens the listening mode, as the small player of any app opens its large one. Away
 * from the recited page the tap goes back to it instead.
 */
@Composable
private fun RecitedAyah(
    state: ListeningState,
    away: Boolean,
    returnToAyah: () -> Unit,
    openListening: () -> Unit,
    modifier: Modifier = Modifier,
    hint: Boolean = true,
) {
    val colors = AyWaBayanThemeTokens.colors
    val action = stringResource(if (away) Res.string.listening_return else Res.string.listening_mode)
    Column(
        modifier
            .fillMaxHeight()
            .clickable(onClickLabel = action, role = Role.Button, onClick = if (away) returnToAyah else openListening)
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                state.key.arabicReference(),
                Modifier.weight(1f, fill = false),
                color = colors.text,
                style = MaterialTheme.typography.labelLargeEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (hint &&
                !away
            ) {
                Icon(painterResource(Res.drawable.ic_expand), null, Modifier.size(14.dp), tint = colors.tint)
            }
        }
        Text(
            when {
                state.failed -> stringResource(Res.string.study_audio_failed)
                away -> action
                else -> state.reciter.name
            },
            // The secondary colour of the dark themes is too faint for a name worth reading.
            color = if (away || state.failed) colors.tint else colors.text.copy(alpha = 0.76f),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Starts from the first ayah of the page on screen. */
@Composable
internal fun rememberListenFromPage(
    position: ReaderPosition,
    pages: ReaderPages,
    start: (AyahKey) -> Unit,
): () -> Unit {
    val scope = rememberCoroutineScope()
    return {
        scope.launch {
            val first =
                pages
                    .load(position.currentPage + 1)
                    ?.page
                    ?.ayahs
                    ?.firstOrNull()
            first?.let { start(it.key) }
        }
    }
}
