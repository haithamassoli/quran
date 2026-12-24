package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlin.math.abs

// How the pages of text and the column follow the voice of the reader.

/**
 * The word the reader is reciting ([com.haithamassoli.aywabayan.ui.reader.VoiceFollow]), tinted in its ayah. Only
 * the page on screen brings it into view ([reveal]), clear of the bars that stand over the list by [above] and
 * [below].
 */
@Immutable
internal class FollowedWord(
    val word: Int,
    val reveal: Boolean,
    val above: Float,
    val below: Float,
)

/**
 * The recited word of [followed] for its ayah's text. On the page on screen ([reveal]) a recited ayah out of sight is
 * scrolled to first: its text can bring the word's line into view only once it is laid out.
 */
@Composable
internal fun rememberFollowedWord(
    listState: LazyListState,
    rows: List<TafsirRow>,
    followed: WordRef?,
    reveal: Boolean,
    contentPadding: PaddingValues,
): FollowedWord? {
    val index = followed?.let { word -> rows.indexOfFirst { it is TafsirRow.Ayah && it.ayah.key == word.ayah } } ?: -1
    LaunchedEffect(listState, index, reveal) {
        if (!reveal || index < 0) return@LaunchedEffect
        if (listState.layoutInfo.visibleItemsInfo.none { it.index == index }) listState.animateScrollToItem(index)
    }
    if (followed == null || index < 0) return null
    val density = LocalDensity.current
    val above = with(density) { contentPadding.calculateTopPadding().toPx() }
    val below = with(density) { contentPadding.calculateBottomPadding().toPx() }
    return remember(followed.word, reveal, above, below) { FollowedWord(followed.word, reveal, above, below) }
}

/**
 * The recited word of [followed] in the column. Its line stays in the upper half of the screen, so that what comes
 * next shows before it is due, and the page in the middle ([TextColumn.currentPage]) is the one being recited. An
 * ayah on this page or a neighbour is scrolled to; a farther one waits for the reader's own jump, which goes into the
 * history ([com.haithamassoli.aywabayan.ui.reader.ReaderPosition.follow]).
 */
@Composable
internal fun rememberFollowedInColumn(
    column: TextColumn,
    rows: ColumnRows,
    list: LazyListState,
    followed: WordRef?,
    contentPadding: PaddingValues,
): FollowedWord? {
    val index = followed?.let { rows.rowOf(it.ayah) }
    LaunchedEffect(column, list, index, column.jumps) {
        if (index == null) return@LaunchedEffect
        // An ayah that starts under the reader's finger is gone to once they let go.
        snapshotFlow { list.isScrollInProgress }.first { !it }
        if (abs(rows.pageOf(index) - column.currentPage) > 1) return@LaunchedEffect
        if (list.layoutInfo.visibleItemsInfo.none { it.index == index }) list.animateScrollToItem(index)
    }
    if (followed == null || index == null) return null
    val density = LocalDensity.current
    val above = with(density) { contentPadding.calculateTopPadding().toPx() }
    val below by remember(list) { derivedStateOf { list.layoutInfo.viewportSize.height / 2f } }
    return remember(followed.word, above, below) { FollowedWord(followed.word, reveal = true, above, below) }
}

/**
 * Scrolls the list just enough that the line of the recited word shows, as each word is heard. Once per word, on the
 * text's first layout: a pinch lays the text out again at every step, and the line under the fingers must stay put.
 */
@Composable
internal fun FollowedWordInView(
    requester: BringIntoViewRequester,
    layout: () -> TextLayoutResult?,
    range: IntRange,
    followed: FollowedWord,
) {
    val laidOut by rememberUpdatedState(layout)
    LaunchedEffect(requester, range, followed.reveal) {
        if (!followed.reveal) return@LaunchedEffect
        val layout = snapshotFlow { laidOut() }.filterNotNull().first()
        if (range.first >= layout.layoutInput.text.length) return@LaunchedEffect
        val line = layout.getLineForOffset(range.first)
        val area =
            Rect(
                left = 0f,
                top = layout.getLineTop(line) - followed.above,
                right = layout.size.width.toFloat(),
                bottom = layout.getLineBottom(line) + followed.below,
            )
        requester.bringIntoView(area)
    }
}
