package com.haithamassoli.aywabayan.ui.annotations

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.withTimeoutOrNull

// The taps of the annotated text. Neither detector consumes a press before it is a tap, so that the gestures already
// on these screens keep working: a drag scrolls the list or turns the page, two fingers size the text, and a long
// press selects text to copy.

/**
 * What the taps of one screen remember between two gestures. A tap anywhere in the list closes the selection
 * ([TafsirAnnotator.tapInList]), unless a segment or a note marker took it; the list cannot tell from the release
 * alone, since the ayah rows consume every tap for their long press, like the segments do.
 */
internal class SegmentTaps {
    /**
     * The release a segment or a note marker took last, by its finger and its time. The finger alone is not enough:
     * iOS gives the next tap the same pointer id.
     */
    private var claimed: Pair<PointerId, Long>? = null

    /**
     * Whether a long press on the text started a text selection (to copy), which the next tap only ends. Compose does
     * not say whether text is selected: since its new text menu, not even through `LocalTextToolbar`.
     */
    var textSelected = false

    fun claim(up: PointerInputChange) {
        claimed = up.id to up.uptimeMillis
    }

    /** A tap anywhere in the list ending with [up], after the segments had theirs: whether it was not on a segment. */
    fun tapInList(up: PointerInputChange): Boolean {
        textSelected = false
        val taken = claimed == (up.id to up.uptimeMillis)
        claimed = null
        return !taken
    }
}

/**
 * Calls [onTap] with the position of a tap on this element: a drag past the touch slop, a second finger, a press
 * something else took, a long press or a text selection on screen ([selectionActive]) make it no tap. A long press
 * calls [onLongPress] instead: it starts a text selection, which the next tap only ends. When [onTap] handles it, the
 * release is consumed and given to [onClaimed], so that the list around the text ([detectTapsOutside])
 * knows the tap was taken.
 */
internal suspend fun PointerInputScope.detectSegmentTaps(
    selectionActive: () -> Boolean,
    onLongPress: () -> Unit,
    onClaimed: (PointerInputChange) -> Unit,
    onTap: (Offset) -> Boolean,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    if (selectionActive()) return@awaitEachGesture
    when (val end = awaitPressEnd(down, PointerEventPass.Main, takenEnds = true)) {
        PressEnd.LongPress -> {
            onLongPress()
        }

        PressEnd.Other -> {
            Unit
        }

        is PressEnd.Released -> {
            val up = end.up
            if (!up.isConsumed && !selectionActive() && onTap(up.position)) {
                up.consume()
                onClaimed(up)
            }
        }
    }
}

/**
 * Calls [onTap] with the release of every tap on this element, taken or not: the caller asks whether a segment took
 * it ([SegmentTaps.tapInList]). Looks at the release after everything inside did ([PointerEventPass.Final]).
 */
internal fun Modifier.detectTapsOutside(onTap: (PointerInputChange) -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            val end = awaitPressEnd(down, PointerEventPass.Final, takenEnds = false)
            if (end is PressEnd.Released) onTap(end.up)
        }
    }

/** How a press that may be a tap ends. */
private sealed interface PressEnd {
    data object LongPress : PressEnd

    /** A drag, a second finger, or ([awaitPressEnd]'s `takenEnds`) a press something else took. */
    data object Other : PressEnd

    class Released(
        val up: PointerInputChange,
    ) : PressEnd
}

private suspend fun AwaitPointerEventScope.awaitPressEnd(
    down: PointerInputChange,
    pass: PointerEventPass,
    takenEnds: Boolean,
): PressEnd =
    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        var end: PressEnd? = null
        while (end == null) {
            val event = awaitPointerEvent(pass)
            val change = event.changes.singleOrNull()?.takeIf { it.id == down.id }
            end =
                when {
                    change == null -> PressEnd.Other
                    (change.position - down.position).getDistance() > viewConfiguration.touchSlop -> PressEnd.Other
                    !change.pressed -> PressEnd.Released(change)
                    takenEnds && change.isConsumed -> PressEnd.Other
                    else -> null
                }
        }
        end
    } ?: PressEnd.LongPress
