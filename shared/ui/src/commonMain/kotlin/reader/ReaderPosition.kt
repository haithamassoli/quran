package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import kotlinx.coroutines.flow.filterNotNull
import kotlin.math.abs

/** Both layouts share a zero-based page index. Only the active layout owns a pixel offset. */
internal class ReaderPosition(
    initial: ReadingAnchor,
    vertical: Boolean,
    pace: MutableIntState = mutableIntStateOf(AutoScroll.NORMAL),
) {
    val pager = PagerState(currentPage = initial.page) { Mushaf.PAGE_COUNT }
    val list = if (vertical) LazyListState(initial.first, initial.offset) else null
    val autoScroll = list?.let { AutoScroll(it, pace) }
    var settledPage by mutableIntStateOf(initial.page)

    val currentPage by derivedStateOf {
        if (list == null) {
            pager.currentPage
        } else {
            val layout = list.layoutInfo
            val middle = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            layout.visibleItemsInfo.firstOrNull { it.offset + it.size > middle }?.index
                ?: list.firstVisibleItemIndex
        }
    }

    val moving get() = list?.isScrollInProgress ?: pager.isScrollInProgress

    suspend fun turn(forward: Boolean) {
        val target = currentPage + if (forward) 1 else -1
        if (target in 0 until Mushaf.PAGE_COUNT) jump(target)
    }

    /** Moves along with the recitation: a neighbouring page turns, a farther one is jumped to. */
    suspend fun follow(
        index: Int,
        onJump: () -> Unit,
    ) {
        val distance = abs(index - currentPage)
        when {
            distance == 0 -> {}

            distance > 1 -> {
                onJump()
                jump(index)
            }

            list != null -> {
                list.animateScrollToItem(index)
            }

            else -> {
                pager.animateScrollToPage(index)
            }
        }
    }

    suspend fun jump(index: Int) {
        autoScroll?.stop()
        if (list != null) list.scrollToItem(index) else pager.scrollToPage(index)
    }
}

// A single saved position prevents navigation from restoring a stale horizontal page after a round trip
// through Settings. Preserve the partially visible first page too when returning to the same vertical list.
internal data class ReadingAnchor(
    val page: Int,
    val first: Int = page,
    val offset: Int = 0,
)

private val anchorSaver =
    listSaver<ReadingAnchor, Int>(
        save = { listOf(it.page, it.first, it.offset) },
        restore = { ReadingAnchor(it[0], it[1], it[2]) },
    )

@Composable
internal fun rememberReaderPosition(
    startPage: Int,
    verticalScroll: Boolean,
    tafsirMode: Boolean,
    practicing: Boolean,
    onSettle: (Int) -> Unit,
): ReaderPosition {
    val vertical = verticalScroll && !tafsirMode && !practicing
    var anchor by rememberSaveable(stateSaver = anchorSaver) { mutableStateOf(ReadingAnchor(startPage - 1)) }
    val pace = rememberSaveable { mutableIntStateOf(AutoScroll.NORMAL) }
    val position = remember(vertical) { ReaderPosition(anchor, vertical, pace) }
    LaunchedEffect(position, onSettle) {
        snapshotFlow {
            if (position.moving) return@snapshotFlow null
            val page = position.currentPage
            val list = position.list
            if (list == null) {
                ReadingAnchor(page)
            } else if (list.layoutInfo.visibleItemsInfo.isNotEmpty()) {
                ReadingAnchor(page, list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
            } else {
                null
            }
        }.filterNotNull().collect { stopped ->
            anchor = stopped
            position.settledPage = stopped.page
            onSettle(stopped.page + 1)
        }
    }
    return position
}
