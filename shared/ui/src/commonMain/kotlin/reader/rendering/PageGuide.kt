package io.github.haithamassoli44.quran.ui.reader.rendering

import androidx.compose.runtime.Immutable
import io.github.haithamassoli44.quran.core.mushaf.JuzEntry
import io.github.haithamassoli44.quran.core.mushaf.SurahEntry

/**
 * Where a page sits in the mushaf, for the page slider's preview: the surahs it holds and its juz.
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

    /** The juz of [page], or `null` before the first juz (only with an incomplete index). */
    fun juzOf(page: Int): Int? = juzs.lastOrNull { it.startPage <= page }?.number
}
