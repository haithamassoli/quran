package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

/**
 * A swipe on this element, which lies over the page, turns the page of [position], or scrolls the vertical pages, as
 * one on the page itself does. What covers the page keeps the pager from the finger, and the index drawer around them
 * both would take the swipe instead. What this element leaves behind when it goes is for [RestsOnWholePage].
 *
 * The page is moved from here rather than handed the touches: those would reach its words and numbers too.
 */
@Composable
internal fun Modifier.swipesPage(position: ReaderPosition): Modifier {
    // As the page has it: a list one way, or pages turned the other way.
    val column = position.column
    val list = if (column != null) column.list else position.list
    if (column != null || list != null) {
        return if (list == null) this else scrollable(list, Orientation.Vertical, reverseDirection = true).noPageKeys()
    }
    val pager = position.textPage.pager ?: position.pager
    val flick = with(LocalDensity.current) { FlickVelocity.toPx() }
    // Not reversed, whatever the ambient direction: the next page is at the left, as in MushafPager.
    return scrollable(
        pager,
        Orientation.Horizontal,
        flingBehavior = remember(pager, flick) { PageSettle(pager, flick) },
    ).noPageKeys()
}

/**
 * Keeps Page Up and Page Down from the scrolling around a focused button: it would move the page by the height or the
 * width of this element, not by a page. The keys are the page's only while the focus is there ([turnedByKeys]).
 */
private fun Modifier.noPageKeys(): Modifier = onKeyEvent { it.key == Key.PageUp || it.key == Key.PageDown }

/**
 * Brings the pager to a whole page when a swipe ended between two: what was swiped over ([swipesPage]) can close with
 * the finger still on it, or before the page has come to rest, and takes the end of the swipe with it.
 */
@Composable
internal fun RestsOnWholePage(position: ReaderPosition) {
    val pager = position.textPage.pager ?: position.pager
    LaunchedEffect(pager) {
        val between = { !pager.isScrollInProgress && abs(pager.currentPageOffsetFraction) > WHOLE }
        // Not collectLatest: the pager moves as it is brought to the page, and that would cancel what moves it.
        snapshotFlow(between).filter { it }.collect {
            // Again until it rests: a swipe that ends as this starts can cancel it and be cancelled itself, and the flow
            // would not tell of a pager that is between two pages as before.
            while (between()) {
                // Between a drag and the settling that ends it the pager stands still for a moment too.
                delay(LET_GO)
                // A finger on the page cancels the way there. Its own coroutine ends then, not this one.
                if (between()) launch { pager.animateScrollToPage(pager.currentPage) }.join()
            }
        }
    }
}

/**
 * Ends a swipe on a whole page. The pager's own behaviour cannot be borrowed: it goes by where the last finger on the
 * pager itself went, and would turn the page the way of an earlier swipe.
 */
private class PageSettle(
    private val pager: PagerState,
    private val flick: Float,
) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        val from = pager.currentPage + pager.currentPageOffsetFraction
        val to = settledPage(from, initialVelocity, flick).coerceIn(0, pager.pageCount - 1)
        val distance = (to - from) * pager.layoutInfo.run { pageSize + pageSpacing }
        var moved = 0f
        // Over at the page, without the spring's swing past it: until then a tap is taken for a hold on the page.
        AnimationState(0f, initialVelocity).animateTo(distance, SettleSpring) {
            val arrived = abs(value) >= abs(distance) && value * distance >= 0f
            moved += scrollBy((if (arrived) distance else value) - moved)
            if (arrived) cancelAnimation()
        }
        // Fractions of a pixel are lost on the way.
        with(pager) { updateCurrentPage(to) }
        return 0f
    }
}

/** The page a swipe let go at [at] comes to rest on: the next one its way after a [flick], else the nearest. */
internal fun settledPage(
    at: Float,
    velocity: Float,
    flick: Float,
): Int =
    when {
        velocity >= flick -> ceil(at).toInt()
        velocity <= -flick -> floor(at).toInt()
        else -> at.roundToInt()
    }

/** A second, as fast as the pager asks for. */
private val FlickVelocity = 400.dp

/** The pager's own: at rest within a pixel. */
private val SettleSpring = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 1f)

/** Of a page: less than a pixel or two that a snap was rounded by. */
private const val WHOLE = 0.01f

private val LET_GO = 100.milliseconds
