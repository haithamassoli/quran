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
 * is above the fold and the controls below it. A phone on its side does the same as the tablet with a smaller panel
 * ([Panes.compact]): the bar below the page and its controls would leave it too little of the height. A phone held
 * upright and a cover screen have the bar under the page.
 */
internal sealed interface PracticeLayout {
    /**
     * The page as wide as the window over one slim bar, which stays; the other controls float over the page and hide
     * ([PracticeOverPage]).
     */
    data object Rows : PracticeLayout

    /**
     * The panel from the left edge to [panelEnd], the page from [pageStart] to the step rail at the right edge
     * ([page]).
     *
     * @param compact a phone on its side ([WindowShape.sideways]): the panel holds the top row and the controls
     *   only, as the rows of a phone do, and the tools stay in their sheet, which opens across the window.
     */
    data class Panes(
        val panelEnd: Dp,
        val pageStart: Dp,
        val compact: Boolean = false,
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
 * ([WindowShape.panes]) on a fold, or a spine in a window tall enough for the full panel. A window on its side too
 * low for that ([WindowShape.sideways], a phone) splits in its middle as well, with the compact panel: the page,
 * which the memorization always fits whole, is then as tall as the window instead of a sixth of it.
 */
internal fun practiceLayout(shape: WindowShape): PracticeLayout {
    val tabletop = tabletopSplit(shape)
    val panes = shape.panes?.takeIf { it.onFold || shape.size.height >= PanesMinHeight }
    val middle = shape.size.width / 2
    return when {
        tabletop != null -> PracticeLayout.Tabletop(tabletop.pageEnd, tabletop.controlsStart)
        panes != null -> PracticeLayout.Panes(panes.leftEnd - PanelGutter, panes.rightStart + PaneGutter)
        shape.sideways -> PracticeLayout.Panes(middle - PanelGutter, middle + PaneGutter, compact = true)
        else -> PracticeLayout.Rows
    }
}

/**
 * Whether a tap off the text shows and hides the controls: where they float over the page, and only while no take
 * listens, which leaves nothing on screen but its own bar, nor «استمع وردّد» stands in their place.
 */
internal fun Memorization.hidesControls(shape: WindowShape): Boolean =
    practiceLayout(shape) == PracticeLayout.Rows && !recitation.active && !listen.open

/** The panel's span: from its margin at the left edge, inside [leftInset], to [PracticeLayout.Panes.panelEnd]. */
internal fun PracticeLayout.Panes.panel(leftInset: Dp): ClosedRange<Dp> {
    val start = leftInset + PanelMargin
    return start..maxOf(start, panelEnd)
}

/** Room the step rail takes at the right edge: the cutout or navigation bar there, its margin, itself and a gap. */
private fun stepRailRoom(inset: Dp): Dp = inset + StepRailMargin + RailWidth + RailGap

/** Between the page and the fold, as between the facing pages and theirs ([SpreadGutter]), and as in [tabletopSplit]. */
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
