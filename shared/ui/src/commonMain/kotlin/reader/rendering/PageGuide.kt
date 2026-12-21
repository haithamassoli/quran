package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.runtime.Immutable
import com.haithamassoli.aywabayan.core.mushaf.JuzEntry
import com.haithamassoli.aywabayan.core.mushaf.SurahEntry

/**
 * Where a page sits in the mushaf, for the page slider's preview and the toolbar's surah button: the surahs it holds,
 * its juz and the surahs on either side of it.
 *
 * Built from the surah and juz indexes, which are loaded once, so it answers for every page the thumb passes
 * without reading the page itself.
 *
 * The surahs are every surah with at least one ayah on the page, which can be more than the page header names:
 * the header of page 587 names only «الانفطار», though «المطففين» starts on it. The juz is the last one starting
 * on or before the page, as in the index drawer, so on the two pages where a juz starts below the first line
 * (121 and 201) it is the new juz, while the header still names the previous one.
 */
@Immutable
internal class PageGuide(
    surahs: List<SurahEntry>,
    juzs: List<JuzEntry>,
) {
    private val surahs = surahs.sortedBy { it.number }
    private val juzs = juzs.sortedBy { it.startPage }

    /** The surahs with ayahs on [page], in mushaf order. */
    fun surahsOn(page: Int): List<SurahEntry> = surahs.filter { page in it.startPage..it.endPage }

    /**
     * Whether moving the slider from page [from] to page [to] passes into another surah: the last surah on the
     * two pages differs. Each surah boundary counts once whichever way the thumb moves, however many pages a
     * single drag event skips.
     */
    fun crossesSurah(
        from: Int,
        to: Int,
    ): Boolean = lastSurahOn(from) != lastSurahOn(to)

    private fun lastSurahOn(page: Int): Int? = surahs.lastOrNull { page in it.startPage..it.endPage }?.number

    /**
     * Where «السورة السابقة» goes from [page]: the last surah starting before it. Inside a surah that is the surah
     * itself, as a player's "previous" first goes back to the start of the track; on a surah's first page it is the
     * surah before. `null` on the first page.
     */
    fun surahBefore(page: Int): SurahEntry? = surahs.lastOrNull { it.startPage < page }

    /** Where «السورة التالية» goes from [page]: the first surah starting after it, `null` from the last page. */
    fun surahAfter(page: Int): SurahEntry? = surahs.firstOrNull { it.startPage > page }

    /** The juz of [page], or `null` before the first juz (only with an incomplete index). */
    fun juzOf(page: Int): Int? = juzs.lastOrNull { it.startPage <= page }?.number
}
