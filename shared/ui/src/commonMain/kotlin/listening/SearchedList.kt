package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import kotlinx.coroutines.flow.drop

// The lists of the listening sheets that are searched: the surahs, the voices and the downloads.

/**
 * A [list] under its [head], the title and what else stays in place over it, with [gap] between them. On a phone on its
 * side the head stands beside the list and holds the search: one above the other, the head and the keyboard left no
 * room for a single match.
 *
 * One layout for both, so that a search in the head keeps the focus, and the keyboard, when the phone turns.
 *
 * @param listWidth what a row of the list needs beside the head. The list has half of the width, and up to three fifths
 *   of the narrow pane beside the fold of a phone.
 */
@Composable
internal fun SearchedList(
    head: @Composable () -> Unit,
    gap: Dp = 0.dp,
    listWidth: Dp = 0.dp,
    list: @Composable () -> Unit,
) {
    val sideways = LocalWindowShape.current.sideways
    val scroll = rememberScrollState()
    Layout(
        content = {
            Column(if (sideways) Modifier.verticalScroll(scroll) else Modifier) { head() }
            Box { list() }
        },
    ) { (headPart, listPart), constraints ->
        val width = constraints.maxWidth
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        if (sideways) {
            val between = ColumnGap.roundToPx()
            val room = width - between
            val besideHead = maxOf(room / 2, minOf(listWidth.roundToPx(), room * 3 / 5))
            val headWidth = room - besideHead
            val placedHead = headPart.measure(loose.copy(minWidth = headWidth, maxWidth = headWidth))
            val placedList = listPart.measure(loose.copy(minWidth = besideHead, maxWidth = besideHead))
            layout(width, maxOf(placedHead.height, placedList.height)) {
                placedHead.placeRelative(0, 0)
                placedList.placeRelative(headWidth + between, 0)
            }
        } else {
            val placedHead = headPart.measure(loose)
            val top = placedHead.height + gap.roundToPx()
            val placedList = listPart.measure(loose.copy(maxHeight = (constraints.maxHeight - top).coerceAtLeast(0)))
            layout(width, top + placedList.height) {
                placedHead.placeRelative(0, 0)
                placedList.placeRelative(0, top)
            }
        }
    }
}

/** A search and its matches, with what they keep while the phone turns or another page shows in their place. */
@Stable
internal class SearchedPlace(
    val field: TextFieldState,
    val list: LazyListState,
) {
    /** The item the search or its first match was last laid out as; `null` before the first time. */
    var first: Int? = null
}

/**
 * Keeps the matches in sight in the list of [place], which upright begins with two items: what stands above the search,
 * and the search. On a phone on its side ([sideways]) both are in the head, and the list is the matches alone.
 *
 * - Each change of the search scrolls to the search itself, or to the first match: what stands above would take the
 *   room the keyboard leaves. A list that comes back with a search typed before keeps its place.
 * - A list at its beginning stays there when the phone turns, also behind the surahs of one of its reciters. It would
 *   follow its first row, and come back upright with the search scrolled out of sight.
 */
@Composable
internal fun MatchesInSight(
    place: SearchedPlace,
    sideways: Boolean,
) {
    val first = if (sideways) 0 else 1
    SideEffect {
        val before = place.first
        if (before != null && before != first && place.list.firstVisibleItemIndex <= before) {
            place.list.requestScrollToItem(0)
        }
        place.first = first
    }
    LaunchedEffect(place, first) {
        // Requested rather than awaited: a scroll by the reader would cancel a suspended one, and end the collection.
        snapshotFlow { place.field.text.toString() }.drop(1).collect { place.list.requestScrollToItem(first) }
    }
}

private val ColumnGap = 24.dp
