package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.data.study.PrintedAyah
import kotlinx.coroutines.flow.first

/**
 * The rows of the text mushaf in one column: every page of the Quran under the last, each opening with its number.
 * All of them are made at once, from about 700,000 characters. A column that loaded its pages as they came would
 * guess the height of those above, and the line being read would jump whenever a guess was wrong.
 *
 * @param ayahs the whole Quran in order.
 */
internal class ColumnRows(
    ayahs: List<PrintedAyah>,
) {
    val rows: List<TafsirRow>

    /** The page of each row. */
    private val pages: IntArray

    /** The first row of each page, by page number; that of a page without ayahs is the next page's. */
    private val firstRows = IntArray(Mushaf.PAGE_COUNT + 1)

    /** How much text each page holds, by page number: the automatic scroll gives every page its minute. */
    private val pageLengths = IntArray(Mushaf.PAGE_COUNT + 1)

    private val ayahRows = HashMap<AyahKey, Int>(ayahs.size * 2)

    init {
        val basmala = ayahs.firstOrNull { it.key == AyahKey(1, 1) }?.text
        val rowPages = mutableListOf<Int>()
        var page = 0
        rows =
            buildList {
                for (ayah in ayahs) {
                    while (page < ayah.page) firstRows[++page] = size
                    if (firstRows[page] == size) add(TafsirRow.PageStart(page))
                    addSurahOpening(ayah.key, basmala)
                    ayahRows[ayah.key] = size
                    add(TafsirRow.Ayah(TafsirPageAyah(ayah.key, ayah.text, tafsirs = emptyList())))
                    pageLengths[page] += ayah.text.length
                    while (rowPages.size < size) rowPages += page
                }
            }
        pages = rowPages.toIntArray()
    }

    fun pageOf(row: Int): Int = pages[row.coerceIn(pages.indices)]

    fun firstRow(page: Int): Int = firstRows[page].coerceAtMost(rows.lastIndex)

    fun rowOf(ayah: AyahKey): Int? = ayahRows[ayah]

    fun pageLength(page: Int): Int = pageLengths[page]

    /** How much text row [index] holds; 0 for a title or a page's number. */
    fun length(index: Int): Int = (rows[index] as? TafsirRow.Ayah)?.ayah?.text?.length ?: 0
}

/**
 * Where the column opens: at the top of [page], at its [ayah] when given, or exactly where the reader left it, [offset]
 * pixels into [row].
 */
internal data class ColumnPlace(
    val page: Int,
    val row: Int? = null,
    val offset: Int = 0,
    val ayah: AyahKey? = null,
)

/**
 * The position of the vertical text mushaf: one list of all the pages ([ColumnRows]), in page numbers as printed.
 * Until its rows are read ([show]) it stands where it was last sent.
 */
@Stable
internal class TextColumn(
    initial: ColumnPlace,
) {
    /** Where the column was last sent, by the reader's saved place or by a jump. */
    private var sent by mutableStateOf(initial)

    /** Where the list stood right after that. While it has not moved since, [currentPage] is the page asked for. */
    private var landed by mutableStateOf<Pair<Int, Int>?>(null)

    /** Counts the jumps: what waits for one to bring its ayah near looks again after each. */
    var jumps by mutableIntStateOf(0)
        private set

    var rows by mutableStateOf<ColumnRows?>(null)
        private set

    /** Made with the [rows]: a list laid out empty would forget the place it is given. */
    var list by mutableStateOf<LazyListState?>(null)
        private set

    val moving: Boolean get() = list?.isScrollInProgress == true

    /**
     * The page in the middle of the screen. A page may be shorter than half a screen (small text on a tablet): right
     * after a jump it is the page asked for, not the one that reaches the middle, and at the very end it is the last.
     */
    val currentPage: Int by derivedStateOf {
        val rows = rows
        val list = list
        val shown = list?.layoutInfo?.visibleItemsInfo.orEmpty()
        val scrolled = landed != null && shown.isNotEmpty() && list?.place != landed
        if (rows == null || list == null || !scrolled) {
            sent.page
        } else if (!list.canScrollForward) {
            Mushaf.PAGE_COUNT
        } else {
            val layout = list.layoutInfo
            val middle = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            rows.pageOf((shown.firstOrNull { it.offset + it.size > middle } ?: shown.last()).index)
        }
    }

    fun show(rows: ColumnRows) {
        if (this.rows === rows) return
        list = LazyListState(rowOf(sent, rows), sent.offset)
        landed = null
        this.rows = rows
    }

    /** The list was laid out for the first time: near the end of the Quran it may stand higher than it was sent. */
    fun land() {
        if (landed == null) landed = list?.place
    }

    /** Whether some of [page] is on screen, clear of the bars. */
    fun shows(page: Int): Boolean {
        val rows = rows
        val shown = list?.uncovered().orEmpty()
        if (rows == null || shown.isEmpty()) return page == sent.page
        return page in rows.pageOf(shown.first().index)..rows.pageOf(shown.last().index)
    }

    /** Opens [page] at its top, or at its [ayah]. Before the rows are read, that is where the column will open. */
    suspend fun jump(
        page: Int,
        ayah: AyahKey? = null,
    ) {
        send(ColumnPlace(page, ayah = ayah))
        jumps++
    }

    /**
     * Goes to [ayah], pointed at on the mushaf page beside the text. The page stays the one [ayah] is on, also where
     * the next page reaches the middle of the screen: the mushaf would turn away from under the reader's finger. Not
     * counted in [jumps]: a recitation under way must not take the text straight back.
     */
    suspend fun reveal(ayah: AyahKey) {
        val rows = rows ?: return
        val row = rows.rowOf(ayah) ?: return
        send(ColumnPlace(rows.pageOf(row), ayah = ayah))
    }

    /**
     * Moves on with a recitation to [ayah]: in view ([startAt]), and its page the current one even where the next
     * reaches the middle of the screen. The mushaf page beside the text marks the ayah, so it must be the one with it.
     *
     * @return false when the column was sent elsewhere before its text was laid out: it opens there. Later on a jump
     *   ends the scroll here, as a finger does.
     */
    suspend fun follow(ayah: AyahKey): Boolean {
        val before = sent to jumps
        snapshotFlow { isLaidOut || isSentFrom(before, ayah) }.first { it }
        val stays = !isSentFrom(before, ayah)
        val rows = rows
        val list = list
        val row = rows?.rowOf(ayah)
        if (stays && list != null && row != null) {
            list.startAt(row)
            sent = ColumnPlace(rows.pageOf(row), ayah = ayah)
            landed = list.place
        }
        return stays
    }

    private val isLaidOut get() = list?.layoutInfo?.visibleItemsInfo?.isNotEmpty() == true

    /** A jump is counted only once it has landed, and one to the same place shows only in the count. */
    private fun isSentFrom(
        before: Pair<ColumnPlace, Int>,
        ayah: AyahKey,
    ) = sent to jumps != before && sent.ayah != ayah

    private suspend fun send(place: ColumnPlace) {
        sent = place
        val rows = rows
        val list = list
        if (rows != null && list != null) {
            list.scrollToItem(rowOf(place, rows))
            landed = list.place
        }
    }

    private fun rowOf(
        place: ColumnPlace,
        rows: ColumnRows,
    ): Int = place.row ?: place.ayah?.let(rows::rowOf) ?: rows.firstRow(place.page)

    private val LazyListState.place get() = firstVisibleItemIndex to firstVisibleItemScrollOffset
}
