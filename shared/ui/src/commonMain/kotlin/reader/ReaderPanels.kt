package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.settings.OpenSessions
import com.haithamassoli.aywabayan.ui.app.LentSession
import com.haithamassoli.aywabayan.ui.designsystem.attempt
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.hifz.HifzSession
import com.haithamassoli.aywabayan.ui.hifz.rememberHifzSession
import com.haithamassoli.aywabayan.ui.listening.PlaybackTurn
import com.haithamassoli.aywabayan.ui.wird.WirdDoor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * What the bottom bar opens. [scroll] is null where the page cannot scroll by itself: the tafsir mode, whose pages
 * hold the tafsirs. [follow] is null there too: the tafsir mode is read at the reader's own pace.
 */
internal class ReaderActions(
    val index: () -> Unit,
    val listen: () -> Unit,
    val scroll: (() -> Unit)?,
    val display: () -> Unit,
    /** The key of the tajweed colours, beside the mode. */
    val tajweedKey: () -> Unit,
    val follow: (() -> Unit)?,
    /** «حفظي», over the reader, on today's portion or on its tests. */
    val hifz: (tests: Boolean) -> Unit,
    /** «وردي», over the reader, and how far it is today. */
    val wird: WirdDoor,
)

/** What is open over the page or runs on it. Saved: a rotation or a visit to another screen brings it back. */
@Stable
internal class ReaderPanels(
    searching: MutableState<Boolean>,
    practicing: MutableState<Boolean>,
    display: MutableState<Boolean>,
    tajweedKey: MutableState<Boolean>,
    scrolling: MutableState<Boolean>,
    surah: MutableState<SurahRequest?>,
    /** Today's portion of «حفظي», recited over the page. */
    val hifz: HifzSession,
) {
    var searching by searching
    var practicing by practicing
    var display by display
    var tajweedKey by tajweedKey
    val scroll = ScrollSession(scrolling)

    /** The card of a surah, from its name on the page or from the index ([SurahSheets]). */
    var surah by surah

    /** «المتشابهات», opened from the page or from the actions of an ayah. The memorization has its own request. */
    var similar by mutableStateOf<ComparisonRequest?>(null)

    // One instance, so that the pages are not composed again with each change of the bars.
    private val openSimilar: (ComparisonRequest) -> Unit = { similar = it }

    /** Opens [similar], and null while the reader recalls or [reciting]: its words would be the answer. */
    fun similarOpener(reciting: Boolean = false) = openSimilar.takeUnless { practicing || reciting }

    fun openSurah(
        page: Int,
        surah: Int,
    ) {
        this.surah = SurahRequest(surah, page)
    }

    /** A sheet the bars or the page open is over the page. */
    val sheet get() = display || tajweedKey || similar != null || surah != null

    /**
     * What an icon shortcut asks of the memorization's sheets, which [PracticeChrome] does once it is on screen. Not
     * saved: a shortcut that has not reached the reader is kept by the activity (see `AndroidAppShortcuts.kt`).
     */
    var sheetRequest by mutableStateOf<PracticeSheetRequest?>(null)

    /** What Back leaves first; null leaves Back to the system. */
    val back: (() -> Unit)?
        get() =
            when {
                searching -> ({ searching = false })
                practicing -> ({ practicing = false })
                scroll.active -> scroll::end
                else -> null
            }
}

/** @param practicing whether the reader opens in memorization, as the last session left it. */
@Composable
internal fun rememberReaderPanels(practicing: Boolean): ReaderPanels {
    val searching = rememberSaveable { mutableStateOf(false) }
    val practicing = rememberSaveable { mutableStateOf(practicing) }
    val display = rememberSaveable { mutableStateOf(false) }
    val tajweedKey = rememberSaveable { mutableStateOf(false) }
    val scrolling = rememberSaveable { mutableStateOf(false) }
    val surah = rememberSaveable(stateSaver = SurahRequest.Saver) { mutableStateOf(null) }
    val hifz = rememberHifzSession()
    return remember { ReaderPanels(searching, practicing, display, tajweedKey, scrolling, surah, hifz) }
}

/**
 * What moves the page by itself, one at a time: the automatic scroll, the recitation or the reader's own voice
 * ([VoiceFollow]). Starting one ends or pauses the others; the voice pauses a recitation or «الإذاعة», which the
 * microphone would hear.
 */
@Stable
internal class ReaderSessions(
    private val scroll: ScrollSession,
    private val listening: ReaderListening,
    private val voice: VoiceFollow,
    private val turn: PlaybackTurn = PlaybackTurn(),
) {
    /** Controls stay at the foot of the page, which must not run under them. */
    val docked get() = scroll.active || listening.ayah != null || voice.running

    /** The page moves by itself: the tips wait rather than cover the lines being read. */
    val moving get() = isPageTaken(scroll, voice)

    /**
     * Something plays, moves the page or listens, which the store's review prompt must not interrupt. Not while reading
     * aloud is introduced or failed either: both show a dialog.
     */
    val busy get() = voice.phase != VoiceFollow.Phase.IDLE || moving || listening.playing

    /** The recited ayah: the voice's while it is followed, not the paused recitation's. */
    val recited get() = if (voice.running) voice.selection else listening.selection

    /** What the recitation repeats, tinted under the ayah being heard. */
    val repeated get() = if (voice.running) null else listening.repeated

    fun controls(
        autoScroll: AutoScroll?,
        returnToAyah: (page: Int, ayah: AyahKey) -> Unit,
        openListening: () -> Unit,
    ): SessionControls? =
        voiceControls()
            ?: scroll.controls(autoScroll)
            ?: listening.controls(returnToAyah) { openListeningMode(openListening) }

    private fun voiceControls(): SessionControls? =
        if (voice.running) SessionControls(listening = false) { VoiceFollowBar(voice) } else null

    fun listen(from: AyahKey) {
        yieldToRecitation()
        listening.listen(from)
    }

    fun openListeningMode(open: () -> Unit) {
        yieldToRecitation()
        open()
    }

    fun beginScroll() {
        listening.giveWay()
        voice.end()
        scroll.begin()
    }

    /**
     * A paused recitation keeps its place and its bar for when the voice ends. Nothing is stopped while the
     * explanation shows: «إلغاء» leaves the scroll and the recitation as they were. [onStart] runs with them.
     */
    fun follow(onStart: () -> Unit) {
        voice.request {
            scroll.end()
            listening.giveWay()
            turn.pause()
            onStart()
        }
    }

    /** The memorization tools take the place of the controls, so nothing may keep running behind them. */
    fun endAll() {
        scroll.end()
        voice.end()
        listening.close()
        turn.end()
    }

    /** What else moves the page gives way to the recitation, also when a paused one plays again without [listen]. */
    fun yieldToRecitation() {
        scroll.end()
        voice.end()
    }
}

/** Whether the automatic scroll or the reader's own voice has the page, and not a recitation. */
internal fun isPageTaken(
    scroll: ScrollSession,
    voice: VoiceFollow,
) = scroll.active || voice.running

/**
 * The row of what runs over the page, for the foot of the reader.
 *
 * @param listening the recitation's: the toolbar's play button gives way to it, and moves into its play button.
 * @param opened whether it opened something over its row, which a tap elsewhere, Back or the toolbar [close]s.
 * @param content the row. The recitation's makes its play button the one the toolbar's moves into, with the
 *   [ListenMorph] the toolbar gives it ([ToolbarRow]); the rails, which have no such button, give none.
 */
@Immutable
internal class SessionControls(
    val listening: Boolean,
    val opened: () -> Boolean = { false },
    val close: () -> Unit = {},
    val content: @Composable (morph: ListenMorph?) -> Unit,
)

/**
 * A headset, the lock screen or the notification can resume the paused recitation behind the reader's back. The
 * scroll would hide its controls and run under it, and the microphone would hear the reciter and turn the pages too.
 * «الإذاعة» comes back the same way. It leaves the page alone, and so the scroll.
 */
@Composable
internal fun rememberReaderSessions(
    scroll: ScrollSession,
    listening: ReaderListening,
    voice: VoiceFollow,
): ReaderSessions {
    val turn = koinInject<PlaybackTurn>()
    val sessions = remember(scroll, listening, voice) { ReaderSessions(scroll, listening, voice, turn) }
    LaunchedEffect(sessions) { snapshotFlow { listening.playing }.collect { if (it) sessions.yieldToRecitation() } }
    // The first is how often one began before.
    LaunchedEffect(turn, voice) { turn.taken.drop(1).collect { voice.end() } }
    return sessions
}

/**
 * Memorization left open when the app went away, which the next launch opens again
 * ([com.haithamassoli.aywabayan.data.settings.OpenSessions]). Kept apart from [ReaderPanels.practicing], which is
 * saved state: that survives a rotation or the system ending the process, not the reader closing the app.
 */
internal class OpenPractice(
    private val settings: OpenSessions,
    scope: CoroutineScope,
    private val logger: Logger,
) {
    /** Memorization began or ended: the next launch opens the reader the way it is now, unless a link began it. */
    val session =
        LentSession { open ->
            scope.launch { logger.attempt("remember the open memorization") { settings.setMemorizationOpen(open) } }
        }

    /** Whether the reader opens in memorization; read by [load]. */
    var reopen = false
        private set

    suspend fun load() {
        reopen = logger.loadOrNull("the open memorization") { settings.memorizationOpen.first() } ?: false
    }
}
