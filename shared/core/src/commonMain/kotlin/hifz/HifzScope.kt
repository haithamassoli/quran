package com.haithamassoli.aywabayan.core.hifz

import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import kotlinx.serialization.Serializable

/**
 * Parts of the Quran put together to be asked about: two ajza' and a surah, say. It names them as the reader did, so a
 * test they keep grows with what they memorize of a juz. All of it empty is everything memorized.
 */
@Serializable
data class HifzScope(
    val juzs: List<Int> = emptyList(),
    val surahs: List<Int> = emptyList(),
    val pages: List<HifzPages> = emptyList(),
    /** [MushafUnit.id]s: what a suggestion picked ([hifzSuggestions]). */
    val units: List<Int> = emptyList(),
    /** Places in the list of all ayahs, to ask about themselves and not about what is around them. */
    val ayahs: List<Int> = emptyList(),
) {
    val isEverything: Boolean
        get() = juzs.isEmpty() && surahs.isEmpty() && pages.isEmpty() && units.isEmpty() && ayahs.isEmpty()
}

/** The same parts in the order of the Quran, with the pages that meet as one range. */
internal fun HifzScope.sorted(): HifzScope {
    val ranges = mutableListOf<HifzPages>()
    for (next in pages.sortedBy { it.first }) {
        val before = ranges.lastOrNull()
        if (before == null || next.first > before.last + 1) {
            ranges += next
        } else {
            ranges[ranges.lastIndex] = HifzPages(before.first, maxOf(before.last, next.last))
        }
    }
    return HifzScope(juzs.sorted(), surahs.sorted(), ranges, units.sorted(), ayahs.sorted())
}

/** Pages [first] to [last]. */
@Serializable
data class HifzPages(
    val first: Int,
    val last: Int,
)

/** The units it is about, memorized or not, each once and in the order of the Quran. */
internal fun HifzScope.resolved(): List<MushafUnit> {
    if (isEverything) return MushafUnits.all
    val parts =
        juzs.flatMap(MushafUnits::ofJuz) +
            surahs.flatMap(MushafUnits::ofSurah) +
            pages.flatMap { (it.first..it.last).flatMap(MushafUnits::ofPage) } +
            units.mapNotNull(MushafUnits::of) +
            ayahs.map { MushafUnits.ofAyah(ayahAt(it)) }
    return parts.distinctBy { it.id }.sortedBy { it.id }
}

/** Without what names no place of the mushaf. */
internal fun HifzScope.repaired(): HifzScope =
    HifzScope(
        juzs = juzs.filter { it in 1..MushafUnits.JUZS }.distinct(),
        surahs = surahs.filter { it in 1..Surahs.all.size }.distinct(),
        pages = pages.filter { it.first in 1..it.last && it.last <= Mushaf.PAGE_COUNT }.distinct(),
        units = units.filter { it in MushafUnits.all.indices }.distinct(),
        ayahs = ayahs.filter { it in AllAyahs.indices }.distinct(),
    )

/** Ayahs [from] to [to] of [surah], to name what a test is about. */
@Serializable
data class HifzPlace(
    val surah: Int,
    val from: Int,
    val to: Int,
)

/** The memorized units as stretches: those that follow each other in a surah are one. */
internal fun List<HifzUnit>.places(): List<HifzPlace> =
    sortedBy { it.id }.fold(mutableListOf()) { places, unit ->
        val surah = unit.mushaf.surah
        val last = places.lastOrNull()
        if (last != null && last.surah == surah && last.to + 1 == unit.from) {
            places[places.lastIndex] = last.copy(to = unit.to)
        } else {
            places += HifzPlace(surah, unit.from, unit.to)
        }
        places
    }

/** Whether it was chosen whole: a few questions about everything memorized, or about a surah, are no test of a juz. */
internal fun HifzTest.covers(
    juz: Int,
    pages: IntRange,
): Boolean {
    val ranges = scope?.pages ?: listOf(HifzPages(firstPage, lastPage)).filter { surah == null }
    return scope?.juzs.orEmpty().contains(juz) || ranges.any { it.first <= pages.first && it.last >= pages.last }
}
