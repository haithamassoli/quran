package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape

/**
 * The tafsir beside its page. This file holds where the tafsir mode puts its list and its page for the shape of the
 * window, as `ReaderLayout.kt` does for the mushaf: sizes in dp, x counted from the window's left edge whatever the
 * layout direction, so the rules are tested without a screen; [TafsirMode] only places what these return.
 *
 * Where the mushaf would open two facing pages ([fitsSpread]), the tafsir mode keeps one page in the right half
 * and its tafsir in the left half, as a printed tafsir sets the text beside its commentary. Everywhere else the
 * tafsir fills the window, as on a phone.
 *
 * @param tafsirLeft where the list's pane starts: beside the left rail.
 * @param tafsirRight where it ends: a gap before the fold or the spine.
 * @param pageLeft where the page starts, in the right half.
 * @param pageWidth the page's width: never wider than its height suits, so it is drawn whole without scrolling.
 */
internal data class TafsirBesidePage(
    val tafsirLeft: Dp,
    val tafsirRight: Dp,
    val pageLeft: Dp,
    val pageWidth: Dp,
)

/**
 * The page in the right pane and the tafsir in the left one, or `null` where the tafsir fills the window. The page
 * keeps [SpreadGutter] from the fold as each page of a spread does, and is centred between it and the right rail.
 * Unlike the pages of a spread ([spreadLayout]) it never takes the rail's room: the tafsir mode keeps its rails, so
 * a rail over the page would hide some of its words all the time.
 *
 * @param leftRoom what the left rail takes from the left edge ([railsPadding]).
 * @param rightRoom what the right rail takes from the right edge.
 * @param rightInset what the system keeps at the right edge, under the rail: the page never runs under it (the
 *   iPhone Duo's status bar stands there while the tafsir mode keeps its bars).
 */
internal fun tafsirBesidePage(
    shape: WindowShape,
    leftRoom: Dp,
    rightRoom: Dp,
    rightInset: Dp = 0.dp,
): TafsirBesidePage? {
    val panes = shape.panes?.takeIf { fitsSpread(shape) } ?: return null
    val start = panes.rightStart + SpreadGutter
    val outer = (shape.size.width - rightInset - start).coerceAtLeast(0.dp)
    val natural = minOf(outer, shape.size.height * SPREAD_PAGE_RATIO)
    val besideRails = outer + rightInset - rightRoom
    // The tafsir mode keeps its rails: a page under one would lose words for as long as it is read.
    val page = minOf(natural, besideRails.coerceAtLeast(0.dp))
    val slot = besideRails.coerceAtLeast(page)
    return TafsirBesidePage(
        tafsirLeft = leftRoom,
        tafsirRight = maxOf(leftRoom, panes.leftEnd - TafsirSpineGap),
        pageLeft = start + (slot - page) / 2,
        pageWidth = page,
    )
}

/**
 * The room the tafsir list keeps above and below its first and last cards, for what stands over it.
 *
 * @param top the status bar, and the top bar where it is shown.
 * @param bottom the navigation bar, and the toolbar where it floats over the list.
 */
internal data class TafsirListRoom(
    val top: Dp,
    val bottom: Dp,
)

/**
 * A phone held upright has its top bar and its toolbar over the list, as it always had. Rails stand at the sides
 * instead, so the list keeps only the system bars and a gap. In the tabletop pose the list has the upper half to
 * itself: the toolbar and the navigation bar are below the fold, where the reader gives the list no room.
 */
internal fun tafsirListRoom(
    chrome: ReaderChrome,
    statusBar: Dp,
    navigationBar: Dp,
): TafsirListRoom =
    when (chrome) {
        ReaderChrome.BARS -> TafsirListRoom(statusBar + BarHeight, navigationBar + BarHeight + LastCardGap)
        ReaderChrome.RAILS, ReaderChrome.COVER_RAILS -> TafsirListRoom(statusBar + TopGap, navigationBar + LastCardGap)
        ReaderChrome.TABLETOP -> TafsirListRoom(statusBar + TopGap, LastCardGap)
    }

/**
 * A turn that brings the page and its tafsir back in step: the tafsir follows the page to [to], or the page follows
 * the tafsir.
 */
internal data class StepMove(
    val tafsirFollows: Boolean,
    val to: Int,
)

/**
 * Once both pagers stand still, the page on [page] and the tafsir on [tafsir], what brings them back in step after
 * both last showed [inStep]. The one that moved leads. Should both have moved, the page leads: the rails, the
 * index and the recitation move the page, and the reader expects to land where they sent it.
 */
internal fun stepMove(
    inStep: Int,
    page: Int,
    tafsir: Int,
): StepMove? =
    when {
        page == tafsir -> null
        page != inStep -> StepMove(tafsirFollows = true, to = page)
        else -> StepMove(tafsirFollows = false, to = tafsir)
    }

/** Between the tafsir's pane and the fold: with the cards' own margin, the text keeps 24 dp from the crease. */
internal val TafsirSpineGap = 12.dp

/** Between the status bar and the first card when no top bar stands there. */
private val TopGap = 8.dp

/** So that the last card does not touch what is below it. */
private val LastCardGap = 16.dp
