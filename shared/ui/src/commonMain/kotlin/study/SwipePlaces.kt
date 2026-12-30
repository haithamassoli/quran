package com.haithamassoli.aywabayan.ui.study

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * The [places] a swipe goes through side by side: the tabs of the study panel, over the ends of its segments too, and
 * those of the tafsir screen. The view model says where the screen is; the pager tells it where a swipe went
 * ([rememberSwipePlaces]).
 */
@Stable
internal class SwipePlaces<T : Any>(
    val pager: PagerState,
    private val listed: MutableState<List<T>>,
) {
    val places: List<T> get() = listed.value

    /** How many times a tap moved the pager: a text can fade in then, where a swipe slides it in. */
    var jumps by mutableIntStateOf(0)
        private set

    /** Goes to a tapped [place] at once: the way there can be long, over texts that would be laid out for nothing. */
    fun jumpTo(place: T) {
        val index = places.indexOf(place)
        // Not listed while the pager still moves over the places of before: it goes there once it rests.
        if (index < 0 || index == pager.currentPage) return
        jumps++
        pager.requestScrollToPage(index)
    }
}

/**
 * The pager over the places as they are now ([latest]), kept at [current], where the view model is. [onSwipe] is told
 * each place a swipe reaches, as soon as it fills half of the pager, so that the tabs move with the finger; and the
 * place the pager is at whenever the places change, which is no swipe.
 */
@Composable
internal fun <T : Any> rememberSwipePlaces(
    current: T,
    latest: List<T>,
    onSwipe: (T) -> Unit,
): SwipePlaces<T> {
    val listed = remember { mutableStateOf(latest) }
    val pager = rememberPagerState(initialPage = latest.indexOf(current).coerceAtLeast(0)) { listed.value.size }
    // The list stays as it is while the pager moves: the tabs of an ayah that arrive in the middle of a swipe would
    // give the page under the finger another number.
    if (!pager.isScrollInProgress) listed.value = latest
    val places = listed.value
    // Before the new list is laid out, so that another tab never shows for a frame.
    DisposableEffect(pager, places) {
        val index = places.indexOf(current)
        if (index >= 0) pager.requestScrollToPage(index)
        onDispose {}
    }
    LaunchedEffect(pager, places, onSwipe) {
        snapshotFlow { pager.currentPage }.collect { page -> places.getOrNull(page)?.let(onSwipe) }
    }
    return remember(pager) { SwipePlaces(pager, listed) }
}

/**
 * The [body] of the place the screen is in; a swipe to the right brings the next one in from the left, as in the
 * mushaf. Only what is on screen is laid out. A place left by a swipe keeps its line for the way back.
 *
 * @param key names a place among the saved ones: Android saves only simple values.
 */
@Composable
internal fun <T : Any> SwipePager(
    places: SwipePlaces<T>,
    key: (T) -> String,
    modifier: Modifier = Modifier,
    body: @Composable (T) -> Unit,
) {
    HorizontalPager(
        state = places.pager,
        modifier = modifier.fillMaxSize(),
        verticalAlignment = Alignment.Top,
        key = { key(places.places[it]) },
    ) { page -> body(places.places[page]) }
}
