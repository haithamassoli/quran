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
import androidx.compose.runtime.mutableIntStateOf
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
import com.haithamassoli.aywabayan.core.listening.RepeatScope
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.listening.ListeningOptions
import com.haithamassoli.aywabayan.ui.listening.ListeningSheet
import com.haithamassoli.aywabayan.ui.listening.ListeningState
import com.haithamassoli.aywabayan.ui.listening.NORMAL_SPEED
import com.haithamassoli.aywabayan.ui.listening.RepeatBeads
import com.haithamassoli.aywabayan.ui.listening.SpeedText
import com.haithamassoli.aywabayan.ui.listening.StepButton
import com.haithamassoli.aywabayan.ui.listening.beaded
import com.haithamassoli.aywabayan.ui.listening.beadsWidth
import com.haithamassoli.aywabayan.ui.listening.playbackToggled
import com.haithamassoli.aywabayan.ui.listening.repeatSpoken
import com.haithamassoli.aywabayan.ui.listening.repeatTally
import com.haithamassoli.aywabayan.ui.listening.speedLabel
import com.haithamassoli.aywabayan.ui.navigation.ClosedByAppShortcut
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_expand
import com.haithamassoli.aywabayan.ui.resources.ic_repeat
import com.haithamassoli.aywabayan.ui.resources.listen_pause
import com.haithamassoli.aywabayan.ui.resources.listening_mode
import com.haithamassoli.aywabayan.ui.resources.listening_play
import com.haithamassoli.aywabayan.ui.resources.listening_return
import com.haithamassoli.aywabayan.ui.resources.listening_speed
import com.haithamassoli.aywabayan.ui.resources.listening_stop
import com.haithamassoli.aywabayan.ui.resources.pack_retry
import com.haithamassoli.aywabayan.ui.resources.repeat_and_speed
import com.haithamassoli.aywabayan.ui.resources.study_audio_failed
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The recitation over the mushaf. The page turns with it while the reader stays on the page being recited. Turning
 * away never stops it and it never pulls the reader back: the bar offers the way back instead. Wherever the voice and
 * the reader meet again, on the page the reader opened or the voice reached, the page follows once more.
 *
 * In the text mushaf the recited ayah itself is followed ([shown]): a page there may be longer than the screen, so a
 * reader who scrolls it out of sight has turned away as much as one who turns the page.
 */
@Stable
internal class ReaderListening(
    private val controller: ListeningController,
    private val pages: ReaderPages,
    state: State<ListeningState>,
    follows: MutableState<Boolean>,
    panel: MutableState<Boolean>,
) {
    val state by state

    /** The page goes along with the voice. */
    var follows by follows

    /**
     * The reader is on the way to a place they asked for ([leave]). Until they are there nothing counts as meeting the
     * voice: the pages they leave may still show its ayah.
     */
    var leaving: Departure? = null

    /** «التكرار» and the speed are open over the bar ([RepeatPanel]). */
    var panelOpen by panel
    private var stepped = false

    /** The reader asked for the ayah to come: wherever they are now, they go to it. */
    var wanted = false

    /** Counts the times the ayah already being heard is asked for again: only the reader may have moved since. */
    var asked by mutableIntStateOf(0)
        private set

    /** The ayah the text mushaf is about to bring into view; `null` once it is, or when the reader turned away. */
    var shown by mutableStateOf<ShownAyah?>(null)

    /** What a page turn under way is to show in the text once it ends; `null` when the page is no longer the voice's. */
    var next: ShownAyah? = null

    /** Counts the times another session took the page ([giveWay]). */
    var takenOver by mutableIntStateOf(0)
        private set

    /**
     * The ayah the pages were last moved for. While they still move to the next one, that it is out of sight says
     * nothing.
     */
    var located by mutableStateOf<AyahKey?>(null)

    /** The page of the recited ayah; null until it is looked up. */
    var page by mutableStateOf<Int?>(null)
        private set

    // The reader screen reads these two, not the whole state: a reciter's download, the sky or the speed change it
    // too, and would recompose the screen with each ayah downloaded.
    val ayah by derivedStateOf { this.state.key.takeIf { this.state.active } }

    val playing by derivedStateOf { this.state.playing }

    /** [state] tells of the pause for another session only a moment later: an ayah looked up meanwhile is not gone to. */
    private val plays get() = playing && (takenOver == 0 || controller.state.value.playing)

    /** The reader is on another page than the voice. */
    val away get() = page != null && !follows

    /** The recited ayah, drawn on its page as a selected one. */
    val selection: PageSelection?
        get() {
            val number = page ?: return null
            return ayah?.let { PageSelection(number, PageHit.Ayah(it)) }
        }

    /** The ayahs heard again and again, for a tint under them. A whole surah would colour page after page, and says nothing. */
    val repeated: ClosedRange<AyahKey>? by derivedStateOf {
        this.state.repeat
            ?.takeIf { it.scope == RepeatScope.PASSAGE || it.scope == RepeatScope.PAGE }
            ?.let { it.from..it.to }
    }

    /** The first and the last ayah of the page being recited; null while it is unknown. */
    suspend fun pageAyahs(): ClosedRange<AyahKey>? {
        val ayahs = page?.let { pages.load(it) }?.page?.ayahs
        return if (ayahs.isNullOrEmpty()) null else ayahs.first().key..ayahs.last().key
    }

    fun listen(from: AyahKey) {
        leaving = null
        follows = true
        wanted = true
        if (from == ayah) asked++
        controller.playFrom(from)
    }

    /** The ayah before or after, which turns the page even while the recitation is paused. */
    fun step(forward: Boolean) {
        stepped = true
        if (forward) controller.nextAyah() else controller.previousAyah()
    }

    /** The controls of the recitation, for the foot of the page. */
    fun controls(
        navigateTo: (page: Int, ayah: AyahKey) -> Unit,
        openListening: () -> Unit,
    ): SessionControls? {
        if (ayah == null) return null
        return SessionControls(
            listening = true,
            opened = { panelOpen },
            close = { panelOpen = false },
        ) { ListeningBar(this, { returnToAyah(navigateTo) }, openListening, it) }
    }

    /** «عُد إلى موضع التلاوة»: to the page of the recited ayah, and in a text to the ayah itself. */
    fun returnToAyah(navigateTo: (page: Int, ayah: AyahKey) -> Unit) {
        val ayah = ayah ?: return
        leaving = null
        follows = true
        val page = page ?: return
        navigateTo(page, ayah)
        shown = ShownAyah(ayah)
    }

    fun close() = controller.close()

    /**
     * Another session takes the page, and the recitation pauses. What it had still to show would move the page under
     * that session, whenever its text is there. A turn under way ends on its page all the same: halfway the pager would
     * stand between two. The reader has not gone away by this: what is in sight goes on telling that.
     */
    fun giveWay() {
        controller.pause()
        dropAsked()
        takenOver++
    }

    /** Nothing asked for so far moves the pages any more. */
    fun dropAsked() {
        stepped = false
        wanted = false
        next = null
        shown = null
    }

    /**
     * The recited ayah is on [page]. A paused recitation moves by itself only when a sleep timer ends it and goes back
     * to the start of the surah: the reader stays.
     *
     * @param shown whether that page is on screen: beside another one it is not the current page. In the text mushaf,
     *   whether the ayah is.
     * @param opening the reader has just opened on these pages: a paused ayah is gone to as well.
     * @return whether the reader goes along to it.
     */
    fun locate(
        page: Int?,
        shown: Boolean,
        follow: Boolean,
        opening: Boolean = false,
    ): Boolean {
        this.page = page
        val moves = follow && (plays || stepped || wanted)
        stepped = false
        follows = page != null && leaving == null && (shown || ((follows || wanted) && moves))
        wanted = false
        if (!follows) this.shown = null
        return follows && (moves || (opening && follow))
    }

    /**
     * The pages came to rest. The page of the recitation is where the reader meets it again, but in the text mushaf only
     * its ayah is ([inText]): on its page alone nothing changes until the text tells ([onTextRests]).
     */
    fun onPageSettled(
        inText: Boolean,
        shows: (Int) -> Boolean,
    ) {
        val met = shows(page ?: return)
        if (!met || !inText) follows = met && leaving == null
        if (!met) shown = null
    }

    /** The text came to rest with the recited ayah in sight or out of it. Not while it is on its way there. */
    fun onTextRests(inSight: Boolean) {
        if (page != null && shown == null) follows = inSight && leaving == null
    }
}

/**
 * @param follow false in the tafsir mode, where the reader studies at their own pace.
 * @param aside whether another session has the page ([ReaderListening.giveWay]).
 */
@Composable
internal fun rememberReaderListening(
    position: ReaderPosition,
    pages: ReaderPages,
    follow: Boolean,
    aside: () -> Boolean,
    onJump: (Int) -> Unit,
): ReaderListening {
    val controller = koinInject<ListeningController>()
    val state = controller.state.collectAsStateWithLifecycle()
    val following = rememberSaveable { mutableStateOf(false) }
    val panel = rememberSaveable { mutableStateOf(false) }
    val listening = remember(controller, pages) { ReaderListening(controller, pages, state, following, panel) }
    val recordJump by rememberUpdatedState(onJump)
    val isAside by rememberUpdatedState(aside)
    val inText = follow && position.textPages
    LaunchedEffect(position, follow) {
        listening.followVoice(position, inText, follow, pages::pageOf, { isAside() }) { recordJump(it) }
    }
    if (inText) {
        LaunchedEffect(listening, position) { listening.showEachAsked(position::showInText) }
        LaunchedEffect(listening, position) { listening.noticeRests(position) }
    }
    LaunchedEffect(listening) {
        // Ended from the lock screen, or gone on to a selected recitation, which has nothing to repeat.
        snapshotFlow { listening.ayah != null && listening.state.excerpt == null }.collect {
            if (!it) listening.panelOpen = false
        }
    }
    LaunchedEffect(position, inText) {
        // The page a layout opens on is not a turn of the reader.
        snapshotFlow { position.settledPage }
            .drop(1)
            // One text scrolls past its pages without turning any: there the ayah tells
            // ([ReaderListening.onTextRests]).
            .filter { position.column == null }
            .collect { listening.onPageSettled(inText) { page -> position.shows(page - 1) } }
    }
    return listening
}

/** @param morph makes the play button the one the toolbar's moves into as the recitation starts ([ToolbarRow]). */
@Composable
internal fun ListeningBar(
    listening: ReaderListening,
    returnToAyah: () -> Unit,
    openListening: () -> Unit,
    morph: ListenMorph? = null,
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
        // The beads stand beside the ayah where both fit, and otherwise a number goes before the reciter.
        val beads = state.repeat?.takeIf { it.beaded && room >= needed + BeadsGap + it.beadsWidth(BeadSize) }
        Column {
            RepeatPanel(listening)
            ListeningBarRow(listening, allSteps, hint, beads != null, returnToAyah, openListening, morph) {
                choosing = true
            }
        }
    }
    ClosedByAppShortcut {
        choosing = false
        listening.panelOpen = false
    }
    if (choosing) ListeningOptions(ListeningSheet.SPEED, state, controller, dismiss = { choosing = false })
}

@Composable
private fun ListeningBarRow(
    listening: ReaderListening,
    allSteps: Boolean,
    hint: Boolean,
    beads: Boolean,
    returnToAyah: () -> Unit,
    openListening: () -> Unit,
    morph: ListenMorph?,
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
            beads = beads,
        )
        if (state.excerpt == null) RepeatButton(listening) else SpeedButton(state.speed, chooseSpeed)
        if (allSteps) {
            StepButton(
                previous = true,
                state.place > state.reach.first,
                { listening.step(forward = false) },
                colors.tint,
            )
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
            onClick = {
                haptics.playbackToggled(state)
                controller.toggle()
            },
            modifier = Modifier.morphingPlayButton(morph),
            loading = state.loading,
        )
        StepButton(previous = false, state.place < state.reach.last, { listening.step(forward = true) }, colors.tint)
    }
}

/** The buttons of the bar with its padding and their gaps, within the bar's width: what the ayah does not get. */
private val AllButtons = 238.dp
private val StepBack = 50.dp
private val ExpandHint = 20.dp

/** «آل عمران: ١٢٣» at the normal text size. */
private val LongReference = 82.dp

private val BeadSize = 7.dp
private val BeadsGap = 6.dp

/** Opens «التكرار» and the speed over the bar, and stands out while something is repeated. */
@Composable
private fun RepeatButton(listening: ReaderListening) {
    val label = stringResource(Res.string.repeat_and_speed)
    val repeat = listening.state.repeat
    val said = listOfNotNull(repeat?.let { repeatSpoken(it) }, speedLabel(listening.state.speed)).joinToString("، ")
    val scheme = MaterialTheme.colorScheme
    val colors =
        if (repeat == null && !listening.panelOpen) {
            IconButtonDefaults.iconButtonColors(contentColor = AyWaBayanThemeTokens.colors.tint)
        } else {
            IconButtonDefaults.iconButtonColors(scheme.primaryContainer, scheme.onPrimaryContainer)
        }
    IconButton(
        onClick = { listening.panelOpen = !listening.panelOpen },
        modifier = Modifier.semantics { stateDescription = said },
        colors = colors,
        shapes = IconButtonDefaults.shapes(),
    ) { Icon(painterResource(Res.drawable.ic_repeat), label) }
}

/** The pace of the voice. It opens the choice of it, and stands out while the reciter is not heard as recorded. */
@Composable
private fun SpeedButton(
    speed: Int,
    choose: () -> Unit,
) {
    val label = stringResource(Res.string.listening_speed)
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
    beads: Boolean = false,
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
        Row(horizontalArrangement = Arrangement.spacedBy(BeadsGap), verticalAlignment = Alignment.CenterVertically) {
            Text(
                state.key.arabicReference(),
                Modifier.weight(1f, fill = false),
                color = colors.text,
                style = MaterialTheme.typography.labelLargeEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (beads) {
                state.repeat?.let { RepeatBeads(it, colors.tint, size = BeadSize) }
            } else if (hint && !away) {
                Icon(painterResource(Res.drawable.ic_expand), null, Modifier.size(14.dp), tint = colors.tint)
            }
        }
        Text(
            when {
                state.failed -> stringResource(Res.string.study_audio_failed)
                away -> action
                state.repeat != null && !beads -> "${repeatTally(state.repeat)} · ${state.voice}"
                else -> state.voice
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
