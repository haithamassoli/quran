package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.settings.OpenSessions
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * What the bottom bar opens. [scroll] is null where the page cannot scroll by itself: the tafsir mode, whose pages
 * are lists of their own.
 */
internal class ReaderActions(
    val index: () -> Unit,
    val listen: () -> Unit,
    val scroll: (() -> Unit)?,
    val display: () -> Unit,
)

/** What is open over the page or runs on it. Saved: a rotation or a visit to another screen brings it back. */
@Stable
internal class ReaderPanels(
    searching: MutableState<Boolean>,
    practicing: MutableState<Boolean>,
    display: MutableState<Boolean>,
    scrolling: MutableState<Boolean>,
) {
    var searching by searching
    var practicing by practicing
    var display by display
    val scroll = ScrollSession(scrolling)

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
internal fun rememberReaderPanels(practicing: Boolean = false): ReaderPanels {
    val searching = rememberSaveable { mutableStateOf(false) }
    val practicing = rememberSaveable { mutableStateOf(practicing) }
    val display = rememberSaveable { mutableStateOf(false) }
    val scrolling = rememberSaveable { mutableStateOf(false) }
    return remember { ReaderPanels(searching, practicing, display, scrolling) }
}

/** What moves the page by itself, one at a time: the automatic scroll or the recitation. */
@Stable
internal class ReaderSessions(
    private val scroll: ScrollSession,
    private val listening: ReaderListening,
) {
    /** Controls stay at the foot of the page, which must not run under them. */
    val docked get() = scroll.active || listening.ayah != null

    fun controls(
        autoScroll: AutoScroll?,
        navigateToPage: (Int) -> Unit,
        openListening: () -> Unit,
    ): (@Composable () -> Unit)? =
        scroll.controls(autoScroll)
            ?: listening.controls(navigateToPage) { openListeningMode(openListening) }

    fun listen(from: AyahKey) {
        scroll.end()
        listening.listen(from)
    }

    fun openListeningMode(open: () -> Unit) {
        scroll.end()
        open()
    }

    fun beginScroll() {
        listening.pause()
        scroll.begin()
    }

    /** The memorization tools take the place of the controls, so nothing may keep running behind them. */
    fun endAll() {
        scroll.end()
        listening.close()
    }
}

/**
 * Memorization left open when the app went away, which the next launch opens again
 * ([com.haithamassoli.aywabayan.data.settings.OpenSessions]). Kept apart from [ReaderPanels.practicing], which is
 * saved state: that survives a rotation or the system ending the process, not the reader closing the app.
 */
internal class OpenPractice(
    private val settings: OpenSessions,
    private val scope: CoroutineScope,
    private val logger: Logger,
) {
    /** Whether the reader opens in memorization; read by [load]. */
    var reopen = false
        private set

    suspend fun load() {
        reopen = logger.loadOrNull("the open memorization") { settings.memorizationOpen.first() } ?: false
    }

    /** Memorization began or ended: the next launch opens the reader the way it is now. */
    fun onChange(open: Boolean) {
        scope.launch {
            attemptOrNull({ settings.setMemorizationOpen(open) }) { e ->
                logger.w(e) { "Could not remember the open memorization" }
            }
        }
    }
}
