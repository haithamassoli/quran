package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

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
