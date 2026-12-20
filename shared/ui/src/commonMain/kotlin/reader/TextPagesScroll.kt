package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.snapshotFlow
import com.haithamassoli.aywabayan.ui.study.tafsir.CurrentTextPage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The automatic scroll of the text mushaf, page by page. One page of text takes a minute at normal speed, as a page
 * of the mushaf does, whatever size the reader pinched the text to: a larger text scrolls faster and reads the same
 * number of words. At the end of a page its last screen stays for its share of the minute, then the next page opens
 * at its top. A page that fits the screen stays for its whole minute.
 */
internal class TextPagesScroll(
    private val page: CurrentTextPage,
) : ScrollSurface {
    override val list: LazyListState? get() = page.list

    /**
     * The height of the whole page of text. Only the items on screen are measured: the others count as their
     * average, which is close enough for a pace, and settles as they come into view.
     */
    override fun pageHeight(list: LazyListState): Int? {
        val layout = list.layoutInfo
        val shown = layout.visibleItemsInfo
        if (shown.isEmpty()) return null
        val measured = shown.sumOf { it.size }
        return measured + measured / shown.size * (layout.totalItemsCount - shown.size)
    }

    override fun dwell(list: LazyListState): Float {
        val layout = list.layoutInfo
        val screen = layout.viewportSize.height - layout.beforeContentPadding - layout.afterContentPadding
        return minOf(pageHeight(list) ?: 0, screen).toFloat()
    }

    override val hasNext: Boolean
        get() = page.pager?.let { it.currentPage < it.pageCount - 1 } == true

    override val interrupted: Boolean get() = page.pager?.isScrollInProgress == true

    override suspend fun next(): Boolean {
        val pager = page.pager?.takeIf { it.currentPage + 1 < it.pageCount } ?: return false
        val last = page.list
        pager.animateScrollToPage(pager.currentPage + 1)
        // The next page may still be reading its text; one that cannot be read ends the session.
        val opened =
            withTimeoutOrNull(OPEN_TIMEOUT_MILLIS) {
                snapshotFlow { page.list?.takeIf { it !== last && it.layoutInfo.totalItemsCount > 0 } }
                    .first { it != null }
            }
        opened?.scrollToItem(0)
        return opened != null
    }

    private companion object {
        const val OPEN_TIMEOUT_MILLIS = 5_000L
    }
}
