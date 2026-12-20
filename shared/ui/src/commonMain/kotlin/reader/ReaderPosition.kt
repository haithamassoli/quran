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
import androidx.compose.ui.geometry.Offset
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import kotlinx.coroutines.flow.filterNotNull
import kotlin.math.abs

/**
 * All layouts share a zero-based page index. Only the active layout owns a pixel offset.
 *
 * @param spread the pager turns pairs of facing pages, an odd page with the even page on its left, as in print.
 *   [currentPage] stays one exact page, so the slider, the history and the last page mean the same in every layout.
 */
internal class ReaderPosition(
    initial: ReadingAnchor,
    vertical: Boolean,
    pace: MutableIntState = mutableIntStateOf(AutoScroll.NORMAL),
    val spread: Boolean = false,
) {
    private val step = if (spread) 2 else 1
    val pager = PagerState(currentPage = initial.page / step) { Mushaf.PAGE_COUNT / step }

    /** The page last asked for, while its pair is open. After a turn it is the first page of the new pair. */
    private var exact by mutableIntStateOf(initial.page)
    val list = if (vertical) LazyListState(initial.first, initial.offset) else null
    val autoScroll = list?.let { AutoScroll(it, pace) }
    var settledPage by mutableIntStateOf(initial.page)

    val currentPage by derivedStateOf {
        if (list == null) {
            if (exact / step == pager.currentPage) exact else pager.currentPage * step
        } else {
            val layout = list.layoutInfo
            val middle = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            layout.visibleItemsInfo.firstOrNull { it.offset + it.size > middle }?.index
                ?: list.firstVisibleItemIndex
        }
    }

    val moving get() = list?.isScrollInProgress ?: pager.isScrollInProgress

    /**
     * The page under [at], a point of a pager [height] pixels high, and how far down that page it lies: in the
     * vertical list the page at its height, of two facing pages the one on its side of the [spine] (the odd page on
     * the right), else the current page.
     */
    fun spotAt(
        at: Offset,
        spine: Float,
        height: Int,
    ): PageSpot {
        val fraction = at.y / height.coerceAtLeast(1)
        val item =
            list?.layoutInfo?.let { layout ->
                val y = at.y.toInt() + layout.viewportStartOffset
                layout.visibleItemsInfo
                    .firstOrNull { y >= it.offset && y < it.offset + it.size }
                    ?.let { PageSpot(it.index, (y - it.offset).toFloat() / it.size.coerceAtLeast(1)) }
            }
        val right = currentPage / step * step
        return when {
            item != null -> item
            !spread || list != null -> PageSpot(currentPage, fraction)
            at.x < spine -> PageSpot((right + 1).coerceAtMost(Mushaf.PAGE_COUNT - 1), fraction)
            else -> PageSpot(right, fraction)
        }
    }

    /** Whether page [index] is the current one, or one of the current pair. */
    fun shows(index: Int) = index / step == currentPage / step

    suspend fun turn(forward: Boolean) {
        val target = (currentPage / step + if (forward) 1 else -1) * step
        if (target in 0 until Mushaf.PAGE_COUNT) jump(target)
    }

    /** Moves along with the recitation: a neighbouring page turns, a farther one is jumped to. */
    suspend fun follow(
        index: Int,
        onJump: () -> Unit,
    ) {
        val distance = abs(index / step - currentPage / step)
        // Of two facing pages the recited one is the current page: a rotation to one page opens that one.
        if (distance <= 1) exact = index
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
                pager.animateScrollToPage(index / step)
            }
        }
    }

    suspend fun jump(index: Int) {
        autoScroll?.stop()
        exact = index
        if (list != null) list.scrollToItem(index) else pager.scrollToPage(index / step)
    }
}

/** A point on the pages: the zero-based [page] and the [fraction] of its height above the point. */
internal data class PageSpot(
    val page: Int,
    val fraction: Float,
)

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
    textPages: Boolean,
    compactSpread: Boolean,
    practicing: Boolean,
    zoom: ReadingZoom,
    onSettle: (Int) -> Unit,
): ReaderPosition {
    // The zoom shows one page at a time, turned like the printed pages ([ReadingZoom.handOff]).
    val zoomed = zoom.zoomed
    val vertical = verticalScroll && !textPages && !practicing && !zoomed
    var anchor by rememberSaveable(stateSaver = anchorSaver) { mutableStateOf(ReadingAnchor(startPage - 1)) }
    val pace = rememberSaveable { mutableIntStateOf(AutoScroll.NORMAL) }
    // Read from the window's shape, so folding, unfolding or turning the device opens the same exact page in the new
    // layout: the position is made again from the anchor, the last page that settled. So does turning on two pages
    // on a phone on its side ([compactSpread]).
    val shape = LocalWindowShape.current
    val facing = fitsSpread(shape) || (compactSpread && fitsCompactSpread(shape))
    val spread = facing && !vertical && !textPages && !practicing && !zoomed
    val position = remember(vertical, spread) { ReaderPosition(zoom.handOff(anchor), vertical, pace, spread) }
    // The view the zoom replaced is restored only as the zoom ends, and only if the layout changes back then: after,
    // it is forgotten, so that it does not come back with a later change of layout.
    LaunchedEffect(zoom, zoomed) { if (!zoomed) zoom.handOff(anchor) }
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
