package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** A stretch of the page or of the window from its top, in px. */
internal data class Stretch(
    val top: Float,
    val bottom: Float,
)

/**
 * Where the page stands while the controls of «استمع وردّد» lie over it, on a phone held upright. They are higher than
 * those of the exercise, and the memorization never changes the size of its page: so the page slides under them
 * instead, as the reader drags it or as far as shows the end that moved or the ayah that is heard.
 */
@Stable
internal class ListenView {
    /** What the top row and the dock leave of the window. A side that nothing stands over is `null`. */
    var clearTop by mutableStateOf<Float?>(null)
    var clearBottom by mutableStateOf<Float?>(null)

    /** The top of the page in the window, where it stands in the exercise. */
    var pageTop by mutableFloatStateOf(0f)

    /** The lines of the page, with room for the handles, and what of them must be in sight: from the page's top. */
    var text by mutableStateOf<Stretch?>(null)
    var focus by mutableStateOf<Stretch?>(null)

    /** How far below its place in the exercise the page is, or above it. */
    var shift by mutableFloatStateOf(0f)
        private set

    private var gliding: Job? = null

    private val range: ClosedFloatingPointRange<Float>?
        get() {
            val top = clearTop ?: return null
            val bottom = clearBottom ?: return null
            val lines = text ?: return null
            return pageShifts(Stretch(top - pageTop, bottom - pageTop), lines)
        }

    /** All that decides where the page belongs. */
    val frame get() = listOf(range, focus)

    /** Where the page belongs now, `0` for its place in the exercise. */
    fun target(): Float {
        val range = range ?: return 0f
        val clear = Stretch(checkNotNull(clearTop) - pageTop, checkNotNull(clearBottom) - pageTop)
        return shiftFor(clear, range, focus, shift)
    }

    /** Whether there is more of the page than fits, for the reader to drag it. */
    val moves: Boolean get() = range?.let { it.start < it.endInclusive } == true

    fun drag(by: Float): Float {
        gliding?.cancel()
        val range = range ?: return 0f
        val before = shift
        shift = (before + by).coerceIn(range)
        return shift - before
    }

    suspend fun glide(
        to: Float,
        spec: FiniteAnimationSpec<Float>,
    ) = coroutineScope {
        gliding = launch { animate(shift, to, animationSpec = spec) { value, _ -> shift = value } }
    }

    fun uncover() {
        clearTop = null
        clearBottom = null
    }
}

/**
 * How far a page may slide for all its [text] to come into the [clear] stretch: from its last line just inside the
 * bottom to its first line just inside the top. Nowhere when the whole text fits, but as far as clears the top.
 */
internal fun pageShifts(
    clear: Stretch,
    text: Stretch,
): ClosedFloatingPointRange<Float> {
    val down = (clear.top - text.top).coerceAtLeast(0f)
    return minOf(down, clear.bottom - text.bottom)..down
}

/** The least the page moves from [now] to bring [focus] into the [clear] stretch: its beginning, if it is longer. */
internal fun shiftFor(
    clear: Stretch,
    range: ClosedFloatingPointRange<Float>,
    focus: Stretch?,
    now: Float,
): Float {
    val shown =
        if (focus == null) now else now.coerceAtMost(clear.bottom - focus.bottom).coerceAtLeast(clear.top - focus.top)
    return shown.coerceIn(range)
}

/** Slides the page under the controls of the listening ([ListenView]) and back to its place after it. */
@Composable
internal fun Modifier.slidesUnder(practice: Memorization?): Modifier {
    val listen = practice?.listen ?: return this
    val view = listen.view
    val spec = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    // Not when the reader drags the page: what was in sight may leave it by the reader's own hand.
    LaunchedEffect(view, spec) { snapshotFlow { view.frame }.collectLatest { view.glide(view.target(), spec) } }
    val drags = rememberScrollableState(view::drag)
    return scrollable(drags, Orientation.Vertical, enabled = listen.open && view.moves)
        .onGloballyPositioned { view.pageTop = it.positionInRoot().y }
        .graphicsLayer { translationY = view.shift }
}
