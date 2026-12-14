package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.AyahKey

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

@Composable
internal fun rememberReaderPanels(): ReaderPanels {
    val searching = rememberSaveable { mutableStateOf(false) }
    val practicing = rememberSaveable { mutableStateOf(false) }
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
            ?: listening.controls({ listening.page?.let(navigateToPage) }) { openListeningMode(openListening) }

    fun listen(from: AyahKey) {
        scroll.end()
        listening.listen(from)
    }

    fun openListeningMode(open: () -> Unit) {
        scroll.end()
        listening.leaveToListeningMode()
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
