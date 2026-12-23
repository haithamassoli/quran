package com.haithamassoli.aywabayan.core.study.quranpedia

import com.haithamassoli.aywabayan.core.AyahKey

/** What the numbers of an edition say about where the commentary on its ayahs is. */
internal class NumberedAyahs(
    /** Ayahs that are explained together, with their page. */
    val items: List<Pair<List<AyahKey>, Int>>,
    /** The lines that have both the number and the words of an ayah. */
    val places: Map<AyahKey, Place>,
)

/**
 * Finds the ayahs whose number opens a line of [pages] that quotes them. That adds the ayahs the source left out to
 * those it [listed], and corrects the page of a few others. The ayahs that share a line («٧٥، ٧٦ - ») stay together.
 */
internal fun numberedAyahs(
    listed: List<Pair<List<AyahKey>, Int>>,
    pages: List<Page>,
    quotations: Quotations,
): NumberedAyahs {
    val items = listed.mapTo(mutableListOf()) { (ayahs, page) -> ayahs.toMutableList() to page }
    val homes = mutableMapOf<AyahKey, MutableList<AyahKey>>()
    for ((ayahs) in items) ayahs.associateWithTo(homes) { ayahs }
    val places = mutableMapOf<AyahKey, Place>()
    for ((keys, at) in quotedLines(listed, pages, quotations)) {
        for (key in keys) if (key !in places) places[key] = at
        val missing = keys.filter { it !in homes }
        if (missing.isNotEmpty()) {
            val home =
                keys.firstNotNullOfOrNull { homes[it] } ?: mutableListOf<AyahKey>().also { items += it to at.page }
            home += missing
            missing.associateWithTo(homes) { home }
        }
    }
    val corrected = items.map { (ayahs, page) -> ayahs.sorted().let { it to (places[it.first()]?.page ?: page) } }
    return NumberedAyahs(corrected, places)
}

/** The numbered lines of [pages] that quote one of the ayahs they are numbered for, with those ayahs. */
private fun quotedLines(
    listed: List<Pair<List<AyahKey>, Int>>,
    pages: List<Page>,
    quotations: Quotations,
): Sequence<Pair<List<AyahKey>, Place>> {
    val surahs = listed.groupBy({ it.second }, { it.first.first().surah })
    var surah = 1
    return pages.asSequence().flatMapIndexed { page, content ->
        val own = (listOf(surah) + surahs[page].orEmpty()).distinct()
        surah = own.max()
        numberedLines(content.content.text).mapNotNull { line ->
            val at = Place(page, line.offset)
            // Where a surah begins, «١، ٢ - » can be of either: the one with more of its words there.
            own
                .map { line.ayahs.mapNotNull { ayah -> AyahKey.of(it, ayah) } }
                .map { keys -> keys to keys.sumOf { quotations.lettersBehindNumber(it, at) } }
                .maxBy { it.second }
                .takeIf { (_, letters) -> letters > 0 }
                ?.let { (keys) -> keys to at }
        }
    }
}

internal class NumberedLine(
    val offset: Int,
    val ayahs: List<Int>,
)

/** The lines of [text] that begin with `٣٠ - ` or `٣٠، ٣١ - `. */
internal fun numberedLines(text: String): Sequence<NumberedLine> =
    NUMBERS.findAll(text).map { line ->
        val numbers =
            DIGITS.findAll(line.value).map { number ->
                number.value.fold(0) { sum, c -> sum * 10 + (c - '٠') }
            }
        NumberedLine(line.range.first, numbers.toList())
    }

private val NUMBERS = Regex("""^\*?[٠-٩]{1,3}(?:[ ،,و]+[٠-٩]{1,3})*[ ،,و]*-""", RegexOption.MULTILINE)
private val DIGITS = Regex("[٠-٩]+")
