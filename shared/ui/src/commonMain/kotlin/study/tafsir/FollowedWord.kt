package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlin.math.abs

// How the pages of text and the column follow the voice of the reader.

/**
 * The word the reader is reciting ([com.haithamassoli.aywabayan.ui.reader.VoiceFollow]), tinted in its ayah. Every ayah
 * is given the same one, for as long as the voice is followed, and asks it for its own word ([wordIn]): a word heard
 * composes the text of the recited ayah again, not the page around it. Only the page on screen brings it into view
 * ([reveal]), clear of the bars that stand over the list by [above] and [below].
 */
@Stable
internal class FollowedWord(
    private val followed: () -> WordRef?,
    val reveal: () -> Boolean,
    val above: Float,
    val below: () -> Float,
) {
    /** The number of the recited word in [ayah]; `null` while it is in another one. */
    @Composable
    fun wordIn(ayah: AyahKey): Int? {
        val word by remember(this, ayah) { derivedStateOf { followed()?.takeIf { it.ayah == ayah }?.word } }
        return word
    }
}

/**
 * The recited word of [followed] for the texts of a page's ayahs. On the page on screen ([reveal]) a recited ayah out of
 * sight is scrolled to first: its text can bring the word's line into view only once it is laid out.
 */
@Composable
internal fun rememberFollowedWord(
    listState: LazyListState,
    rows: List<TafsirRow>,
    followed: (() -> WordRef?)?,
    reveal: () -> Boolean,
    contentPadding: PaddingValues,
): FollowedWord? {
    if (followed == null) return null
    LaunchedEffect(listState, rows, followed, reveal) {
        snapshotFlow { followed()?.ayah?.takeIf { reveal() } }.collectLatest { ayah ->
            val index = rows.indexOfFirst { it is TafsirRow.Ayah && it.ayah.key == ayah }
            val inSight = listState.layoutInfo.visibleItemsInfo.any { it.index == index }
            if (index >= 0 && !inSight) listState.animateScrollToItem(index)
        }
    }
    val density = LocalDensity.current
    val above = with(density) { contentPadding.calculateTopPadding().toPx() }
    val below = with(density) { contentPadding.calculateBottomPadding().toPx() }
    return remember(followed, reveal, above, below) { FollowedWord(followed, reveal, above) { below } }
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
    followed: (() -> WordRef?)?,
    contentPadding: PaddingValues,
): FollowedWord? {
    if (followed == null) return null
    LaunchedEffect(column, rows, list, followed) {
        snapshotFlow { followed()?.let { rows.rowOf(it.ayah) } to column.jumps }.collectLatest { (index, _) ->
            if (index == null) return@collectLatest
            // An ayah that starts under the reader's finger is gone to once they let go.
            snapshotFlow { list.isScrollInProgress }.first { !it }
            if (abs(rows.pageOf(index) - column.currentPage) > 1) return@collectLatest
            if (list.layoutInfo.visibleItemsInfo.none { it.index == index }) list.animateScrollToItem(index)
        }
    }
    val above = with(LocalDensity.current) { contentPadding.calculateTopPadding().toPx() }
    return remember(followed, list, above) {
        FollowedWord(followed, reveal = { true }, above) { list.layoutInfo.viewportSize.height / 2f }
    }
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
    val current by rememberUpdatedState(followed)
    LaunchedEffect(requester, range) {
        snapshotFlow { current.reveal() }.collectLatest { onScreen ->
            if (!onScreen) return@collectLatest
            val layout = snapshotFlow { laidOut() }.filterNotNull().first()
            if (range.first >= layout.layoutInput.text.length) return@collectLatest
            val line = layout.getLineForOffset(range.first)
            val area =
                Rect(
                    left = 0f,
                    top = layout.getLineTop(line) - current.above,
                    right = layout.size.width.toFloat(),
                    bottom = layout.getLineBottom(line) + current.below(),
                )
            requester.bringIntoView(area)
        }
    }
}
