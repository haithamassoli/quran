package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape

/**
 * Where the listening mode puts the ayah and its controls, decided from the shape of the window alone so that a test
 * can walk every device through it.
 *
 * Nothing that is touched may sit on a fold, and each side of one is a screen of its own: two panes meet at the spine
 * with the ayah on the left and everything the thumbs need on the right, and a screen bent like a laptop shows the
 * ayah above the fold and the controls below it. Every distance is measured inside the content area, the window less
 * its [sceneInsets], since the fold is reported in window coordinates and the screen pads itself.
 *
 * A phone held upright, half of a split screen and a phone on its side keep the layouts they had before folds were
 * known: [Single] and [Sideways].
 */
internal sealed interface ListeningArrangement {
    /** The header, the ayah and the controls one above the other. The dial gives way on a low window. */
    data class Single(
        val dial: Boolean,
    ) : ListeningArrangement

    /** A phone on its side: the header and the ayah beside the controls, which scroll, without the dial. */
    data object Sideways : ListeningArrangement

    /**
     * The ayah from the left edge to [stageEnd], the header and the controls from [controlsStart] to the right edge,
     * both measured from the content's left edge.
     */
    data class Panes(
        val stageEnd: Dp,
        val controlsStart: Dp,
        val dial: Boolean,
    ) : ListeningArrangement

    /**
     * The header and the ayah from the top to [stageEnd], the controls from [controlsStart] to the bottom, both
     * measured from the content's top edge.
     */
    data class Stacked(
        val stageEnd: Dp,
        val controlsStart: Dp,
        val dial: Boolean,
    ) : ListeningArrangement
}

/**
 * What the scene keeps clear of: all of the safe-drawing insets but the keyboard. It opens only for the search of a
 * sheet, which makes room for it by itself ([OptionsContent]). A tablet on its side that lost the keyboard's height
 * here was as low as a phone: its two panes became one, the sheet moved out of its pane, and the search field was
 * made anew without the focus, which closed the keyboard again.
 */
@Composable
internal fun sceneInsets(): WindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)

/**
 * Kept clear under the choices of a sheet, or the keyboard. The room goes behind it instead of standing over it: a phone on its
 * side has none to spare.
 */
@Composable
internal fun roomBelowChoices(): WindowInsets =
    WindowInsets.navigationBars
        .add(WindowInsets(bottom = 16.dp))
        .union(WindowInsets.ime)
        .only(WindowInsetsSides.Bottom)

/** Whether the ayah and the controls stand on two sides of a fold of [shape], not of a line on a flat screen. */
internal fun ListeningArrangement.splitByFold(shape: WindowShape): Boolean =
    this is ListeningArrangement.Stacked || (this is ListeningArrangement.Panes && shape.panes?.onFold == true)

/**
 * The arrangement for [shape] when the screen draws in [content], the part of the window inside its insets, in the
 * window's coordinates.
 */
internal fun listeningArrangement(
    shape: WindowShape,
    content: DpRect,
): ListeningArrangement {
    val width = content.right - content.left
    val height = content.bottom - content.top
    val low = height < LowHeight
    return stacked(shape, content, height)
        ?: panes(shape, content, width, height, low)
        ?: if (low && width > SidewaysWidth) {
            ListeningArrangement.Sideways
        } else {
            ListeningArrangement.Single(dial = height >= SingleDialHeight)
        }
}

/**
 * Any horizontal fold across the middle splits the screen, bent on a table or lying flat: the controls below it
 * would otherwise slide over it as the ayah takes its height.
 */
private fun stacked(
    shape: WindowShape,
    content: DpRect,
    height: Dp,
): ListeningArrangement.Stacked? =
    shape.fold?.takeIf { !it.vertical }?.let { fold ->
        val line = fold.center - content.top
        val hinge = (fold.bounds.bottom - fold.bounds.top) / 2
        val controlsStart = line + hinge + Gutter
        ListeningArrangement
            .Stacked(
                stageEnd = line - hinge - Gutter,
                controlsStart = controlsStart,
                dial = height - controlsStart >= StackedDialHeight,
            ).takeIf { line in height * MIDDLE_FROM..height * MIDDLE_TO }
    }

/**
 * A vertical fold always splits the screen, whatever its height. A spine without a fold, the middle of a tablet on its
 * side, only does so when the window is tall enough for the header, the controls and the dial in one column: a phone
 * on its side keeps its own layout.
 *
 * The controls need [PaneWidth]: while a phone turns, the new window comes before the content has its size, and a
 * phone's upright width cut at the middle of its long side left them a few dp, less than the gaps of a button group,
 * which throws. The content then grows into the window, and on its way is as large as a tablet's: the window tells that
 * it is a phone's. Two panes for a moment took the open sheet down, and what was typed in its search with it.
 */
private fun panes(
    shape: WindowShape,
    content: DpRect,
    width: Dp,
    height: Dp,
    low: Boolean,
): ListeningArrangement.Panes? {
    val panes = shape.panes ?: return null
    val stageEnd = panes.leftEnd - content.left - Gutter
    val controlsStart = panes.rightStart - content.left + Gutter
    val tall = !low && !shape.sideways
    val fits = (panes.onFold || tall) && stageEnd > 0.dp && width - controlsStart >= PaneWidth
    return if (fits) ListeningArrangement.Panes(stageEnd, controlsStart, dial = height >= PaneDialHeight) else null
}

/** Kept clear on each side of a spine or a fold, besides the padding of what sits beside it. */
internal val Gutter = 16.dp

/** Below this a window is a phone on its side or half of a split screen. */
private val LowHeight = 480.dp

/** The header, the controls and the dial in one column, with a line of the ayah left between them. */
private val SingleDialHeight = 560.dp

/** A low window wider than this puts the ayah beside the controls: a phone on its side. */
private val SidewaysWidth = 560.dp

/** Narrower than half of a folding phone, with room to spare for one set to show everything larger. */
private val PaneWidth = 200.dp

/** The header, the larger transport, the other controls and the dial, one above the other. */
private val PaneDialHeight = 520.dp

/** The controls and the dial below a horizontal fold. */
private val StackedDialHeight = 400.dp

/** A fold this close to an edge leaves too little on one side; the window lies across it, as one screen. */
private const val MIDDLE_FROM = 0.3f
private const val MIDDLE_TO = 0.7f
