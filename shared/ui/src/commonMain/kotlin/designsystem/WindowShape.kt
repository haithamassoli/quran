package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/**
 * Where a folding screen bends, in the window's coordinates.
 *
 * @param bounds the fold itself: a line, or a band as wide as the hinge on a device that reports one. It is reported
 *   while the screen lies flat too, so the two pages of a spread can meet on it.
 * @param vertical the fold runs from top to bottom, the halves are side by side (a book); otherwise one is above the
 *   other (a laptop, or the tabletop pose).
 * @param halfOpen the screen is bent partway, not flat: a control on the fold would be hard to reach and its halves
 *   face different ways.
 */
@Immutable
data class Fold(
    val bounds: DpRect,
    val vertical: Boolean,
    val halfOpen: Boolean,
) {
    /** The line the halves meet at, across the fold. */
    val center: Dp get() = if (vertical) (bounds.left + bounds.right) / 2 else (bounds.top + bounds.bottom) / 2
}

/**
 * The window the app draws in, and what it means for the layout. Layouts follow the size of the window and the
 * place of the fold, never the name of the device: Apple and Google both ask for it, and the same rules then
 * cover a tablet, a split screen and a phone on its side.
 *
 * - [sideBars]: the reader's bars stand at the left and right edges, where the thumbs rest on a wide screen or on a
 *   short one such as a folding phone's cover screen, instead of across the top and the bottom.
 * - [spine]: the line two panes or two facing pages meet at, the fold when there is one.
 * - [panes]: where the two panes of such a window end and start, clear of the hinge.
 * - [halves]: where the upper and the lower half of a window with a horizontal fold end and start, clear of the hinge.
 * - [tabletop]: the screen is bent along a horizontal fold, with its lower half resting on a table: what is
 *   watched goes above the fold, what is touched below it.
 * - [sideways]: a phone on its side, wide but too low for what a phone held upright stacks: the sheets lay their
 *   content in two columns and the memorization puts its controls beside the page instead of above and below it.
 */
@Immutable
data class WindowShape(
    val size: DpSize,
    val fold: Fold? = null,
) {
    val widthClass: WidthClass =
        when {
            size.width < MEDIUM_WIDTH -> WidthClass.COMPACT
            size.width < EXPANDED_WIDTH -> WidthClass.MEDIUM
            else -> WidthClass.EXPANDED
        }

    val sideBars: Boolean = size.width >= MEDIUM_WIDTH || size.height < size.width * SHORT_WINDOW_RATIO

    val tabletop: Boolean = fold != null && !fold.vertical && fold.halfOpen

    /**
     * Wider than tall, too low for a sheet's sections or the memorization's rows one above the other, and wide enough
     * for two columns: 780 × 360 on a Galaxy S23 on its side, 874 × 402 on an iPhone 17 Pro. The same thresholds
     * put the listening screen's ayah beside its controls (`listeningArrangement`).
     */
    val sideways: Boolean =
        size.width > size.height && size.height < SIDEWAYS_MAX_HEIGHT && size.width >= SIDEWAYS_MIN_WIDTH

    /**
     * From the left edge: a vertical fold, else the middle of a window wide enough and low enough for two panes, a
     * tablet or an open phone held sideways. `null` when the window holds one pane.
     */
    val spine: Dp? =
        fold?.takeIf { it.vertical && it.center in size.width * 0.3f..size.width * 0.7f }?.center
            ?: (size.width / 2).takeIf { widthClass == WidthClass.EXPANDED && size.width > size.height }

    /**
     * The halves above and below a horizontal fold, the line [tabletop] splits the screen at: they meet on each side
     * of the hinge band, as [panes] do, so that neither runs under it.
     */
    val halves: Halves? =
        fold?.takeIf { !it.vertical }?.let { Halves(topEnd = it.bounds.top, bottomStart = it.bounds.bottom) }

    val twoPanes: Boolean get() = spine != null

    /** Room for two columns of a screen of «حفظي» beside each other: a phone on its side, or a window of two panes. */
    val wide: Boolean get() = sideways || twoPanes

    /**
     * The two panes of a window with a [spine], `null` for one pane. Every screen that splits the window splits it
     * here, so the index, the search, Settings, the listening mode and the tafsir meet the page on the same line.
     */
    val panes: Panes? =
        spine?.let { line ->
            // The spine is the fold itself when the window has a vertical one there; its band may be a hinge's width.
            val hinge = fold?.takeIf { it.vertical && it.center == line }?.bounds
            Panes(leftEnd = hinge?.left ?: line, rightStart = hinge?.right ?: line, onFold = hinge != null)
        }

    enum class WidthClass { COMPACT, MEDIUM, EXPANDED }

    /** The upper half of a window from its top to [topEnd], the lower one from [bottomStart] to its bottom. */
    @Immutable
    data class Halves(
        val topEnd: Dp,
        val bottomStart: Dp,
    )

    /**
     * The two panes of a window, from its left edge: the left one from 0 to [leftEnd], the right one from
     * [rightStart] to the right edge. They meet on the fold, or on each side of the hinge band when the device
     * reports one, so that neither runs under it; what stands in them keeps its own gap from that line.
     *
     * @param onFold the panes meet on a fold, not in the middle of a flat screen: a crease runs between them.
     */
    @Immutable
    data class Panes(
        val leftEnd: Dp,
        val rightStart: Dp,
        val onFold: Boolean,
    )

    companion object {
        /** Material's window size classes: a phone held upright is compact, a tablet held sideways expanded. */
        val MEDIUM_WIDTH = 600.dp
        val EXPANDED_WIDTH = 840.dp

        /**
         * Phones held upright are more than twice as tall as they are wide; a folding phone's cover screen is under
         * one and a half times (iPhone Duo, 466 × 678 points).
         */
        const val SHORT_WINDOW_RATIO = 1.6f

        /** Below this height a window on its side lays out [sideways]. */
        val SIDEWAYS_MAX_HEIGHT = 480.dp

        /** The narrowest window [sideways] splits into two columns of about 280 dp each, gaps and margins aside. */
        val SIDEWAYS_MIN_WIDTH = 560.dp
    }
}

/**
 * The shape of the app's window. [ProvideWindowShape] sets it at the root; previews and tests see a phone. Not a static
 * local: a window resized with a finger has a new shape on every frame, and a static one composes the whole app again
 * for each, what never asks for the shape included.
 */
val LocalWindowShape = compositionLocalOf { WindowShape(DpSize(400.dp, 860.dp)) }

/**
 * Measures the window and asks the platform for its fold ([rememberFold]), for every layout below. Recomposes
 * what reads [LocalWindowShape] when the window is resized, rotated, folded or unfolded; the state of each screen
 * stays, so the reader keeps its page and the recitation goes on.
 */
@Composable
fun ProvideWindowShape(content: @Composable () -> Unit) {
    val size = LocalWindowInfo.current.containerDpSize
    // A report can still describe the window as it was before a resize: a fold outside it would give the layouts
    // negative sizes, which Compose refuses with an exception.
    val fold = rememberFold()?.takeIf { it.liesWithin(size) }
    val shape = remember(size, fold) { WindowShape(size, fold) }
    CompositionLocalProvider(LocalWindowShape provides shape, content = content)
}

/** Whether the fold lies inside a window of [size], within a rounding error of its edges. */
internal fun Fold.liesWithin(size: DpSize): Boolean {
    val slack = 1.dp
    return bounds.left >= -slack && bounds.top >= -slack && bounds.right <= size.width + slack &&
        bounds.bottom <= size.height + slack
}

/** The fold of this window, or `null` on a screen that does not fold or while the window does not cross it. */
@Composable
internal expect fun rememberFold(): Fold?
