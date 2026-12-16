package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape

/**
 * Where the memorization puts its page and its controls for the shape of the window. Everything here is a function of
 * sizes in dp, so the rules are tested without a screen; [PracticeChrome] and [practicePadding] only place what these
 * return. X is counted from the window's left edge, as [WindowShape.spine] is; the reader fills its window.
 *
 * Nothing that is touched lies on a fold. An open folding phone or a tablet on its side holds the page in its right
 * half, the side the mushaf is bound on, and a panel of large controls in its left half; bent like a laptop, the page
 * is above the fold and the controls below it. A phone, held upright or on its side, and a cover screen keep the
 * rows above and below the page.
 */
internal sealed interface PracticeLayout {
    /** The top row above the page and the step row, the toolbar and «سمّع» below it. */
    data object Rows : PracticeLayout

    /**
     * The panel from the left edge to [panelEnd], the page from [pageStart] to the step rail at the right edge
     * ([page]).
     */
    data class Panes(
        val panelEnd: Dp,
        val pageStart: Dp,
    ) : PracticeLayout {
        /** The page's span: from [pageStart] to the step rail, which stands at the right edge inside [rightInset]. */
        fun page(
            windowWidth: Dp,
            rightInset: Dp,
        ): ClosedRange<Dp> = pageStart..maxOf(pageStart, windowWidth - stepRailRoom(rightInset))
    }

    /** The page from the top to [pageEnd], above the fold; the controls from [controlsStart] to the bottom. */
    data class Tabletop(
        val pageEnd: Dp,
        val controlsStart: Dp,
    ) : PracticeLayout
}

/**
 * The tabletop pose wherever the reader has it ([ReaderChrome.TABLETOP]). Two panes wherever the window has a spine
 * ([WindowShape.panes]) on a fold, or a spine in a window tall enough for the panel: a phone on its side has a
 * spine too, but too little height for the panel beside a page that could still be read.
 */
internal fun practiceLayout(shape: WindowShape): PracticeLayout {
    val fold = shape.fold?.takeIf { readerChrome(shape) == ReaderChrome.TABLETOP }
    val panes = shape.panes?.takeIf { it.onFold || shape.size.height >= PanesMinHeight }
    return when {
        fold != null -> PracticeLayout.Tabletop(fold.bounds.top - PaneGutter, fold.bounds.bottom + PaneGutter)
        panes != null -> PracticeLayout.Panes(panes.leftEnd - PanelGutter, panes.rightStart + PaneGutter)
        else -> PracticeLayout.Rows
    }
}

/** The panel's span: from its margin at the left edge, inside [leftInset], to [PracticeLayout.Panes.panelEnd]. */
internal fun PracticeLayout.Panes.panel(leftInset: Dp): ClosedRange<Dp> {
    val start = leftInset + PanelMargin
    return start..maxOf(start, panelEnd)
}

/** Room the step rail takes at the right edge: the cutout or navigation bar there, its margin, itself and a gap. */
internal fun stepRailRoom(inset: Dp): Dp = inset + StepRailMargin + RailWidth + RailGap

/** Between the page and the fold, as between the facing pages and theirs ([SpreadGutter]). */
private val PaneGutter = SpreadGutter

/** Between the panel and the fold: its own rounded edge already parts it from the crease. */
private val PanelGutter = 8.dp

/** Around the panel at the edges of the window. */
internal val PanelMargin = 16.dp

/** Between the step rail and the right edge: the right thumb rests there. */
internal val StepRailMargin = 8.dp

/**
 * Below this, two panes without a fold keep the rows: the panel's top row, today's plan, two rows of training cards,
 * the step choice and the toolbar need about this much, and the page beside them would be too small to read.
 */
private val PanesMinHeight = 480.dp
