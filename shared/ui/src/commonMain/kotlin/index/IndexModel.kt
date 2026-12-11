package com.haithamassoli.aywabayan.ui.index

import androidx.compose.runtime.Immutable
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.JuzEntry
import com.haithamassoli.aywabayan.core.mushaf.QuarterEntry
import com.haithamassoli.aywabayan.core.mushaf.SurahEntry

/** The navigation tables of the mushaf, loaded once; everything the index lists are built from. */
internal data class MushafIndexData(
    val surahs: List<SurahEntry>,
    val juzs: List<JuzEntry>,
    val quarters: List<QuarterEntry>,
)

/**
 * The ayahs printed on the page the reader is on, as the first and last ayah in reading order. A surah or
 * quarter is "on the page" when its range of ayahs overlaps this one, which is how the Ayah app picks the rows
 * it highlights. Page numbers alone cannot tell, since a quarter can start at the top of a page or halfway down.
 */
internal data class PageSpan(
    val first: AyahKey,
    val last: AyahKey,
) {
    init {
        require(first <= last) { "$first comes after $last" }
    }
}

/**
 * A row of an index list. [key] is unique within a list and stable across updates.
 *
 * Immutable for Compose: the rows hold :shared:core entries, which Compose cannot see into and would otherwise
 * compare by identity. Every new index state (a page turned, a reading saved) builds new rows; marked, a row whose
 * contents are equal skips recomposition, so only the rows whose `isCurrent` flips are redrawn.
 */
@Immutable
internal sealed interface IndexRow {
    val key: String

    /** «الجزء الأول»; tapping it opens the first page of the juz. */
    data class JuzHeader(
        val juz: JuzEntry,
    ) : IndexRow {
        override val key: String get() = "juz-${juz.number}"
    }

    data class SurahRow(
        val surah: SurahEntry,
        /** Whether the surah is printed on the current page; its badge is then filled with the accent. */
        val isCurrent: Boolean,
    ) : IndexRow {
        override val key: String get() = "surah-${surah.number}"
    }

    data class QuarterRow(
        val quarter: QuarterEntry,
        /** The surah the quarter starts in, for the «البقرة: ٢٦ - الصفحة ٥» subtitle. */
        val surah: SurahEntry,
        val isCurrent: Boolean,
    ) : IndexRow {
        override val key: String get() = "quarter-${quarter.number}"
    }
}

/** One index list and where the current page is in it. Immutable for the reason given at [IndexRow]. */
@Immutable
internal data class IndexList(
    val rows: List<IndexRow>,
    /** Position in [rows] of the first current row, or `null` when no row is current (yet). */
    val firstCurrentRow: Int?,
)

/**
 * The surah list grouped under juz headers: every juz gets a header, followed by the surahs that start in it.
 * A juz in the middle of a long surah (the second, inside al-Baqarah) therefore has a header and no rows,
 * exactly as in the Ayah app.
 */
internal fun surahIndex(
    data: MushafIndexData,
    span: PageSpan?,
): IndexList {
    val surahsByJuz = data.surahs.groupBy { surah -> juzOf(AyahKey(surah.number, 1), data.juzs) }
    val rows =
        data.juzs.flatMap { juz ->
            listOf(IndexRow.JuzHeader(juz)) +
                surahsByJuz[juz.number].orEmpty().map { surah ->
                    IndexRow.SurahRow(
                        surah,
                        isCurrent =
                            span != null && surah.number in span.first.surah..span.last.surah,
                    )
                }
        }
    return IndexList(rows, rows.firstCurrentRow())
}

/** The 240 quarters grouped under juz headers. */
internal fun quarterIndex(
    data: MushafIndexData,
    span: PageSpan?,
): IndexList {
    val surahsByNumber = data.surahs.associateBy { it.number }
    val quarters = data.quarters.sortedBy { it.number }
    val quartersByJuz =
        quarters.withIndex().groupBy(keySelector = { it.value.juz }) { (index, quarter) ->
            val nextStart = quarters.getOrNull(index + 1)?.start
            IndexRow.QuarterRow(
                quarter = quarter,
                surah = surahsByNumber.getValue(quarter.start.surah),
                isCurrent = span != null && quarter.start <= span.last && (nextStart == null || nextStart > span.first),
            )
        }
    val rows = data.juzs.flatMap { juz -> listOf(IndexRow.JuzHeader(juz)) + quartersByJuz[juz.number].orEmpty() }
    return IndexList(rows, rows.firstCurrentRow())
}

/** The number of the juz that [ayah] is in: the last one starting at or before it. */
private fun juzOf(
    ayah: AyahKey,
    juzs: List<JuzEntry>,
): Int = juzs.last { it.start <= ayah }.number

private fun List<IndexRow>.firstCurrentRow(): Int? =
    indexOfFirst { row ->
        when (row) {
            is IndexRow.SurahRow -> row.isCurrent
            is IndexRow.QuarterRow -> row.isCurrent
            is IndexRow.JuzHeader -> false
        }
    }.takeIf { it >= 0 }
