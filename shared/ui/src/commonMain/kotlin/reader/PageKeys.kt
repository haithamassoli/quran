package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** What a key of a hardware keyboard does to the page. */
internal enum class PageKey(
    val forward: Boolean,
) {
    /** The page on the left, the next one, and the page on the right: the arrows point at them, as a swipe does. */
    NEXT(true),
    PREVIOUS(false),

    /** A few lines on or back in what scrolls. */
    DOWN(true),
    UP(false),

    /** A screenful on or back, or a page where nothing scrolls. */
    SCREEN_DOWN(true),
    SCREEN_UP(false),
}

/** What [key] does, `null` for one the reader leaves alone. [shift] turns the space bar back, as in a browser. */
internal fun pageKey(
    key: Key,
    shift: Boolean = false,
): PageKey? =
    when (key) {
        Key.DirectionLeft -> PageKey.NEXT
        Key.DirectionRight -> PageKey.PREVIOUS
        Key.DirectionDown -> PageKey.DOWN
        Key.DirectionUp -> PageKey.UP
        Key.PageDown -> PageKey.SCREEN_DOWN
        Key.PageUp -> PageKey.SCREEN_UP
        Key.Spacebar -> if (shift) PageKey.SCREEN_UP else PageKey.SCREEN_DOWN
        else -> null
    }

/**
 * Tells one press from its echo: Compose reports an arrow key twice on iOS, a few milliseconds apart, and each would
 * turn a page. A key held down repeats more slowly than that, thirty times a second at most, and goes on turning.
 */
internal class KeyPresses(
    private val time: TimeSource = TimeSource.Monotonic,
) {
    private var last: Pair<Key, TimeMark>? = null

    fun isNew(key: Key): Boolean {
        val echo = last?.let { (before, at) -> before == key && at.elapsedNow() < Echo } == true
        if (!echo) last = key to time.markNow()
        return !echo
    }

    private companion object {
        val Echo = 25.milliseconds
    }
}

/**
 * The keys of a hardware keyboard turn and scroll the pages below ([pageKey]) while they hold the focus: when the
 * reader opens or changes its [mode], and again after what stood over it closes or its bars come or go. Tab takes the focus on to the controls,
 * which then have the keys to themselves, in a window of another size too.
 *
 * @param barsVisible whether bars stand over the page, which a screenful does not count.
 * @param enabled nothing is over the page, and the memorization, whose page never turns by itself, is not on.
 */
@Composable
internal fun Modifier.turnedByKeys(
    position: ReaderPosition,
    mode: ReaderMode,
    barsVisible: () -> Boolean,
    enabled: Boolean,
): Modifier {
    // The pages of text keep this room clear whether the bars show or not.
    val room = listRoom()
    val covered = with(LocalDensity.current) { (room.top + room.bottom).toPx() }
    val focus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val presses = remember { KeyPresses() }
    // Not while the back gesture shows the reader under the screen that still has the focus.
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val takes = enabled && lifecycle == Lifecycle.State.RESUMED
    // With the bars too: the button that hid them goes with them, and with it the focus.
    LaunchedEffect(takes, mode, barsVisible()) { if (takes) focus.requestFocus() }
    if (!enabled) return this
    return focusRequester(focus)
        .onKeyEvent { event ->
            val key = event.pageKey() ?: return@onKeyEvent false
            // A release belongs to the press the page took: nothing else may act on it.
            if (event.type == KeyEventType.KeyDown && presses.isNew(event.key)) {
                scope.launch { position.press(key, if (mode.textPages || barsVisible()) covered else 0f) }
            }
            true
        }
        // Not `focusable`, which would be one more stop, without a name, for a screen reader.
        .focusTarget()
}

private fun KeyEvent.pageKey(): PageKey? =
    if (isCtrlPressed || isMetaPressed || isAltPressed) null else pageKey(key, isShiftPressed)

/** @param covered the pixels of the list that something stands over. */
internal suspend fun ReaderPosition.press(
    key: PageKey,
    covered: Float,
) {
    val scrolled = list ?: column?.list ?: textPage.list
    when (key) {
        PageKey.NEXT, PageKey.PREVIOUS -> {
            turn(key.forward)
        }

        else -> {
            val screen = key == PageKey.SCREEN_DOWN || key == PageKey.SCREEN_UP
            val share = if (screen) SCREEN_SHARE else LINE_SHARE
            // At the end of a page of text the next one follows, as the automatic scroll does.
            if (scrolled?.scrollByKey(key.forward, share, covered) != true) turn(key.forward)
        }
    }
}

/** @return whether there was anything left to scroll. */
private suspend fun LazyListState.scrollByKey(
    forward: Boolean,
    share: Float,
    covered: Float,
): Boolean {
    if (if (forward) !canScrollForward else !canScrollBackward) return false
    val height = (layoutInfo.viewportSize.height - covered).coerceAtLeast(0f) * share
    animateScrollBy(if (forward) height else -height)
    return true
}

/** Of the height in sight: about two lines of the mushaf. */
private const val LINE_SHARE = 0.18f

/** The last line stays on screen, for the eye to go on from. */
private const val SCREEN_SHARE = 0.85f
