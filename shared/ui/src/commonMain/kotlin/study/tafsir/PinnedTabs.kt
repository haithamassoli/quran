package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll

/**
 * A [head] that scrolls away, tabs that stay under the top bar then, and the pages of the tabs, each a list with a
 * place of its own ([PinnedTabsState.list] is the one in sight). They scroll as one text: up, the head goes first and
 * then the list; down, the list first. That holds wherever the finger is, on a long ayah as on the text.
 *
 * @param pages the tabs and what is under them, as high as the screen: with the head gone, the tabs are at its top.
 */
@Composable
internal fun PinnedTabs(
    state: PinnedTabsState,
    head: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    pages: @Composable ColumnScope.() -> Unit,
) {
    LaunchedEffect(state) { state.stayPinned() }
    BoxWithConstraints(modifier) {
        val height = maxHeight
        Column(Modifier.fillMaxSize().nestedScroll(state).verticalScroll(state.head, enabled = state.scrolls)) {
            head()
            Column(Modifier.height(height), content = pages)
        }
    }
}

@Composable
internal fun rememberPinnedTabsState(): PinnedTabsState {
    val head = rememberScrollState()
    return remember(head) { PinnedTabsState(head) }
}

/** How far the [head] has scrolled away, and the [list] of the tab in sight, which goes on from there. */
@Stable
internal class PinnedTabsState(
    val head: ScrollState,
) : NestedScrollConnection {
    var list: LazyListState? by mutableStateOf(null)

    /**
     * Whether there is anything to scroll: the pages are as high as the screen, so without this the head would scroll
     * away over a text that is all in sight under it.
     */
    val scrolls: Boolean by derivedStateOf { head.value > 0 || list?.fitsUnder(head.maxValue) != true }

    /**
     * Keeps the tabs under the bar when the head gets higher over them: a phone turned upright, a book that could not be
     * read. The scroll state stays where it was then, which would push the text down.
     */
    suspend fun stayPinned() {
        var before = head.maxValue
        snapshotFlow { head.maxValue }.collect { now ->
            if (before in 1..<now && head.value == before) head.dispatchRawDelta((now - before).toFloat())
            before = now
        }
    }

    /** Scrolls the head away, unless all of the text is in sight under it. */
    suspend fun pin() {
        if (scrolls) head.scrollTo(head.maxValue)
    }

    override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
    ): Offset =
        when {
            !scrolls -> Offset.Zero
            available.y < 0 -> head.take(available.y)
            else -> list.take(available.y)
        }

    // What is left of a drag on the head once it is gone.
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset = if (available.y < 0) list.take(available.y) else Offset.Zero

    /** Moves by [y] of a finger, which scrolls the other way, and returns what it used of it. */
    private fun ScrollableState?.take(y: Float): Offset = Offset(0f, -(this?.dispatchRawDelta(-y) ?: 0f))
}

/** Whether the whole list is in sight although its foot is [below] the screen's by the height of the head. */
private fun LazyListState.fitsUnder(below: Int): Boolean {
    val layout = layoutInfo
    val last = layout.visibleItemsInfo.lastOrNull()
    return last != null && !canScrollBackward && !canScrollForward &&
        last.offset + last.size + layout.afterContentPadding + below <= layout.viewportEndOffset
}
