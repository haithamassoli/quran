package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.haithamassoli.aywabayan.core.AyahKey
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/**
 * The page of the text mushaf on screen, for what moves it from outside: the reader's automatic scroll and the
 * recitation. Each page keeps a list of its own ([TafsirReadingPager]); only the current one, once loaded, is here,
 * never a neighbour the pager lays out beside it. [pager] is the one that holds the lists, which on two panes is not
 * the mushaf's.
 */
@Stable
internal class CurrentTextPage {
    var list by mutableStateOf<LazyListState?>(null)

    /** What [list] shows, one item each. */
    var rows by mutableStateOf<List<TafsirRow>>(emptyList())
    var pager by mutableStateOf<PagerState?>(null)

    /** Brings [ayah] into view ([startAt]) once its page stands still on screen, its text read. */
    suspend fun show(ayah: AyahKey) {
        val (list, row) =
            snapshotFlow {
                val row = rows.indexOfFirst { it is TafsirRow.Ayah && it.ayah.key == ayah }
                list?.let { it to row }?.takeIf { row >= 0 && pager?.isScrollInProgress != true }
            }.filterNotNull().first()
        list.startAt(row)
    }
}

/** The rows on screen, clear of the bars: the padding of the list stands under them. */
internal fun LazyListState.uncovered(): List<LazyListItemInfo> {
    val end = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
    return layoutInfo.visibleItemsInfo.filter { it.offset + it.size > 0 && it.offset < end }
}

/** Whether some of [ayah] is on screen, clear of the bars. */
internal fun LazyListState.shows(ayah: AyahKey): Boolean {
    val key = TafsirRow.Ayah.keyOf(ayah)
    return uncovered().any { it.key == key }
}

/**
 * Scrolls until row [index] can be read to its end, or from its start when it is higher than the screen. A row that
 * is all in sight already stays where it is: the text moves on a screen at a time, not with every ayah.
 */
internal suspend fun LazyListState.startAt(index: Int) {
    val end = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
    val whole = layoutInfo.visibleItemsInfo.any { it.index == index && it.offset >= 0 && it.offset + it.size <= end }
    if (!whole) animateScrollToItem(index)
}
