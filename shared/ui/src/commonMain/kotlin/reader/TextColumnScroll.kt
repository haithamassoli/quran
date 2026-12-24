package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.lazy.LazyListState
import com.haithamassoli.aywabayan.ui.study.tafsir.TextColumn

/**
 * The automatic scroll of the vertical text mushaf. A page takes its minute at normal speed whatever size the reader
 * pinched the text to, as in the horizontal one ([TextPagesScroll]). Only the rows on screen are laid out, so the
 * height of the page is told from its share of the text: as many pixels a letter as the rows on screen take.
 */
internal class TextColumnScroll(
    private val column: TextColumn,
) : ScrollSurface {
    override val list: LazyListState? get() = column.list

    override fun pageHeight(list: LazyListState): Int? {
        val rows = column.rows
        val shown = list.layoutInfo.visibleItemsInfo
        if (rows == null || shown.isEmpty()) return null
        // Zero never in practice: a screen without any ayah.
        val length = shown.sumOf { rows.length(it.index) }.coerceAtLeast(1)
        return (shown.sumOf { it.size }.toLong() * rows.pageLength(column.currentPage) / length).toInt()
    }
}
