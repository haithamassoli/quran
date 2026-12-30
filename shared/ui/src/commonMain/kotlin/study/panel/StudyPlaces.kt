package com.haithamassoli.aywabayan.ui.study.panel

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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn

/**
 * The [places] of the study panel side by side, for a swipe from one to the next, over the ends of the segments too.
 * The view model says where the panel is; the pager tells it where a swipe went ([rememberStudyPlaces]).
 */
@Stable
internal class StudyPlaces(
    val pager: PagerState,
    private val listed: MutableState<List<StudyPlace>>,
) {
    val places: List<StudyPlace> get() = listed.value

    /** How many times a tap moved the panel: its text fades in then, where a swipe slides it in. */
    var jumps by mutableIntStateOf(0)
        private set

    /** Goes to a tapped [place] at once: the way there can be long, over texts that would be laid out for nothing. */
    fun jumpTo(place: StudyPlace) {
        val index = places.indexOf(place)
        // Not listed while the pager still moves over the places of before: it goes there once it rests.
        if (index < 0 || index == pager.currentPage) return
        jumps++
        pager.requestScrollToPage(index)
    }
}

/**
 * The pager over the places of [state], kept where the view model is. [onSwipe] is told each place a swipe reaches, as
 * soon as it fills half of the panel, so that the tabs move with the finger.
 */
@Composable
internal fun rememberStudyPlaces(
    state: StudyPanelUiState,
    onSwipe: (StudyPlace) -> Unit,
): StudyPlaces {
    val current = state.placeIn(state.segment)
    val latest = state.places()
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
    return remember(pager) { StudyPlaces(pager, listed) }
}

/**
 * The [body] of the place the panel is in; a swipe to the right brings the next one in from the left, as in the mushaf.
 * Only what is on screen is laid out. A place left by a swipe keeps its line for the way back, until the next of the
 * [steps]: the pager would keep it past them too, and open an ayah the reader comes back to half-way down.
 */
@Composable
internal fun StudyPlacePager(
    places: StudyPlaces,
    steps: Int,
    modifier: Modifier = Modifier,
    body: @Composable (StudyPlace) -> Unit,
) {
    HorizontalPager(
        state = places.pager,
        modifier = modifier.fillMaxSize().fadesInOn(places.jumps to steps),
        verticalAlignment = Alignment.Top,
        key = { places.places[it].key },
    ) { page ->
        key(steps) { body(places.places[page]) }
    }
}
