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
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.study.tafsir.ColumnPlace
import com.haithamassoli.aywabayan.ui.study.tafsir.CurrentTextPage
import com.haithamassoli.aywabayan.ui.study.tafsir.TextColumn
import kotlinx.coroutines.flow.filterNotNull
import kotlin.math.abs

/**
 * All layouts share a zero-based page index. Only the active layout owns a pixel offset.
 *
 * @param spread the pager turns pairs of facing pages, an odd page with the even page on its left, as in print.
 *   [currentPage] stays one exact page, so the slider, the history and the last page mean the same in every layout.
 * @param textPages the pages are lists of text (the text mushaf, the tafsir mode): the automatic scroll moves the
 *   list of the page on screen ([textPage]) and turns to the next page at its end. With [vertical] they are one list,
 *   the text mushaf's [column], and the pager holds the mushaf page beside it on a wide window.
 * @param onJump told where a [jump] leads before the page is there. A link changes the mode and jumps at once, and the
 *   position that replaces this one for the new mode must open there, not where this one last settled.
 */
internal class ReaderPosition(
    initial: ReadingAnchor,
    vertical: Boolean,
    pace: MutableIntState = mutableIntStateOf(AutoScroll.NORMAL),
    val spread: Boolean = false,
    textPages: Boolean = false,
    private val onJump: (ReadingAnchor) -> Unit = {},
) {
    private val step = if (spread) 2 else 1
    val pager = PagerState(currentPage = initial.page / step) { Mushaf.PAGE_COUNT / step }

    /** The page last asked for, while its pair is open. After a turn it is the first page of the new pair. */
    private var exact by mutableIntStateOf(initial.page)

    /** The vertical mushaf: an item is a page. */
    val list =
        if (vertical && !textPages) {
            initial.takeUnless { it.inText }.let { LazyListState(it?.first ?: initial.page, it?.offset ?: 0) }
        } else {
            null
        }

    /** Of the vertical mushaf, whose offset means nothing in pages of another height. */
    val placeInPage = PlaceInPage(initial.height)

    /** The vertical text mushaf, in printed page numbers. */
    val column =
        if (vertical && textPages) {
            val exactly = initial.takeIf { it.inText }
            TextColumn(ColumnPlace(initial.page + 1, exactly?.first, exactly?.offset ?: 0, initial.ayah))
        } else {
            null
        }
    val textPage = CurrentTextPage()
    val autoScroll =
        when {
            list != null -> AutoScroll(list, pace)
            column != null -> AutoScroll(TextColumnScroll(column), pace)
            textPages -> AutoScroll(TextPagesScroll(textPage), pace)
            else -> null
        }
    var settledPage by mutableIntStateOf(initial.page)

    val currentPage by derivedStateOf {
        if (column != null) {
            column.currentPage - 1
        } else if (list == null) {
            if (exact / step == pager.currentPage) exact else pager.currentPage * step
        } else {
            val layout = list.layoutInfo
            val middle = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            layout.visibleItemsInfo.firstOrNull { it.offset + it.size > middle }?.index
                ?: list.firstVisibleItemIndex
        }
    }

    /** The page on screen, or the facing pair, as printed. */
    val pages: IntRange get() = (currentPage / step * step + 1).let { it until it + step }

    val moving get() = column?.moving ?: list?.isScrollInProgress ?: pager.isScrollInProgress

    /** Whether page [index] is the current one, one of the current pair, or on screen in the text [column]. */
    fun shows(index: Int) = column?.shows(index + 1) ?: (index / step == currentPage / step)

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

            // The column scrolls on to the recited word by itself (rememberFollowedInColumn): the next page comes up
            // from below as its text is reached.
            column != null -> {}

            list != null -> {
                list.animateScrollToItem(index)
            }

            else -> {
                pager.animateScrollToPage(index / step)
            }
        }
    }

    /**
     * Tells where a [jump] is about to lead. Before the jump itself, which runs in a coroutine: the position for a mode
     * that changes together with it may be made first.
     */
    fun aim(
        index: Int,
        ayah: AyahKey? = null,
    ) = onJump(ReadingAnchor(index, ayah = ayah))

    /** @param ayah one on the page that the reader looks for: the text [column] opens at it. */
    suspend fun jump(
        index: Int,
        ayah: AyahKey? = null,
    ) {
        aim(index, ayah)
        autoScroll?.stop()
        exact = index
        when {
            column != null -> column.jump(index + 1, ayah)
            list != null -> list.scrollToItem(index)
            else -> pager.scrollToPage(index / step)
        }
    }

    /** Where the reader is, to open again; `null` while nothing is laid out to tell it. */
    fun anchor(): ReadingAnchor? {
        val scrolled = if (column != null) column.list else list
        return when {
            scrolled == null -> {
                ReadingAnchor(currentPage).takeIf { column == null }
            }

            scrolled.layoutInfo.visibleItemsInfo.isEmpty() -> {
                null
            }

            else -> {
                ReadingAnchor(
                    currentPage,
                    scrolled.firstVisibleItemIndex,
                    scrolled.firstVisibleItemScrollOffset,
                    inText = column != null,
                    height = placeInPage.height,
                )
            }
        }
    }
}

// A single saved position prevents navigation from restoring a stale horizontal page after a round trip
// through Settings. Preserve the partially visible first page too when returning to the same vertical list.
// The items of the vertical mushaf are its pages, those of the text mushaf its ayahs (inText): one means nothing to
// the other, which opens at the page.
internal data class ReadingAnchor(
    val page: Int,
    val first: Int = page,
    val offset: Int = 0,
    val inText: Boolean = false,
    /** Of the pages [offset] was counted in: the window may have another size when the reader comes back. */
    val height: Int = 0,
    /** The one on [page] that a jump looked for, which the text mushaf opens at. Not saved: it only has to outlive it. */
    val ayah: AyahKey? = null,
) {
    /** This place, once the reader came to rest at [stopped]. The ayah is still looked for while its page is open. */
    fun settledAt(stopped: ReadingAnchor) = stopped.copy(ayah = ayah.takeIf { page == stopped.page && !stopped.inText })
}

internal val anchorSaver =
    listSaver<ReadingAnchor, Int>(
        save = { listOf(it.page, it.first, it.offset, if (it.inText) 1 else 0, it.height) },
        // Android can bring back a reader saved before an update: 1.4.0 kept the first three only, 1.5.0 the first four.
        restore = {
            ReadingAnchor(it[0], it[1], it[2], inText = it.getOrNull(3) == 1, height = it.getOrElse(4) { 0 })
        },
    )

/**
 * @param verticalScroll the reader's preference. The tafsir mode and the memorization turn pages whatever it says.
 * @param scrolling the page scrolls by itself, which the mushaf does vertically; the text mushaf keeps its direction.
 */
@Composable
internal fun rememberReaderPosition(
    startPage: Int,
    verticalScroll: Boolean,
    scrolling: Boolean,
    compactSpread: Boolean,
    mode: ReaderMode,
    onSettle: (Int) -> Unit,
): ReaderPosition {
    val textPages = mode.textPages
    val practicing = mode == ReaderMode.PRACTICE
    val vertical =
        when (mode) {
            ReaderMode.TEXT -> verticalScroll
            ReaderMode.TAFSIR, ReaderMode.PRACTICE -> false
            else -> verticalScroll || scrolling
        }
    var anchor by rememberSaveable(stateSaver = anchorSaver) { mutableStateOf(ReadingAnchor(startPage - 1)) }
    val pace = rememberSaveable { mutableIntStateOf(AutoScroll.NORMAL) }
    // Read from the window's shape, so folding, unfolding or turning the device opens the same exact page in the new
    // layout: the position is made again from the anchor, the last page that settled. So does turning on two pages
    // on a phone on its side ([compactSpread]).
    val shape = LocalWindowShape.current
    val facing = fitsSpread(shape) || (compactSpread && fitsCompactSpread(shape))
    val spread = facing && !vertical && !textPages && !practicing
    val position =
        remember(vertical, spread, textPages) {
            ReaderPosition(anchor, vertical, pace, spread, textPages, onJump = { anchor = it })
        }
    LaunchedEffect(position, onSettle) {
        snapshotFlow {
            if (position.moving) null else position.anchor()
        }.filterNotNull().collect { stopped ->
            anchor = anchor.settledAt(stopped)
            position.settledPage = stopped.page
            onSettle(stopped.page + 1)
        }
    }
    return position
}
