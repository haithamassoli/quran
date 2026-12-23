package com.haithamassoli.aywabayan.core.study.quranpedia

import com.haithamassoli.aywabayan.core.AyahKey

/** Splits the pages of [entries] where the commentary of each entry's first ayah opens. */
internal fun openingPassages(
    entries: List<Entry>,
    hasNumbers: Boolean,
    ayahText: (AyahKey) -> String?,
): List<Passage> {
    val pages = entries.printedPages()
    val openings = openings(entries.filter { it.isPrinted }, pages, hasNumbers, ayahText)
    val passages = entries.filterNot { it.isPrinted }.mapTo(mutableListOf()) { Passage(it.ayahs, joined(it.pages)) }
    openings.forEachIndexed { index, opening ->
        val start = if (index == 0) Place(0, 0) else opening.at
        val text = cut(pages, start, openings.getOrNull(index + 1)?.at ?: endOf(pages))
        for ((_, own) in opening.ayahs.groupBy { it.surah }) passages += Passage(own, text)
    }
    return passages
}

/** A position in the text of the printed pages. */
internal data class Place(
    val page: Int,
    val offset: Int,
) : Comparable<Place> {
    override fun compareTo(other: Place): Int = compareValuesBy(this, other, Place::page, Place::offset)
}

internal fun endOf(pages: List<Page>): Place =
    if (pages.isEmpty()) {
        Place(0, 0)
    } else {
        Place(
            pages.lastIndex,
            pages
                .last()
                .content.text.length,
        )
    }

internal fun cut(
    pages: List<Page>,
    start: Place,
    end: Place,
): String =
    StringBuilder()
        .apply {
            for (index in start.page..end.page) {
                val text = pages[index].content.text
                val from = if (index == start.page) start.offset else 0
                val to = if (index == end.page) end.offset else text.length
                // Also for an end at the top of a page: the last footnote may go on at its foot.
                appendPage(pages[index].content, from, to)
            }
        }.toString()

internal class Opening(
    val ayahs: List<AyahKey>,
    val at: Place,
)

/**
 * Where the commentary of each of [entries] opens in [pages], in the order of the book.
 *
 * The source only says on which page that is. The opening is found by the number the edition puts before a quoted
 * ayah when it [hasNumbers], or by the ayah's own words, on that page or at the end of the one before. A quotation
 * can stand in the commentary on another ayah, so the openings have to follow one another as the ayahs do. In a
 * numbered edition the ayahs the source left out are found by their numbers too.
 *
 * Entries that open at the same place are one passage. So is an entry whose opening cannot be told with the entry
 * before it: a passage that starts too early has everything its reader looks for, one cut at a guess has not.
 */
internal fun openings(
    entries: List<Entry>,
    pages: List<Page>,
    hasNumbers: Boolean,
    ayahText: (AyahKey) -> String?,
): List<Opening> {
    val indexOf = mutableMapOf<Pair<BookPage?, String>, Int>()
    pages.forEachIndexed { index, page -> indexOf[page.number to page.content.text] = index }
    val quotations = Quotations(pages, ayahText)
    val finder = OpeningFinder(pages, hasNumbers, quotations)
    // By page first: an edition can treat a few ayahs in an order of its own.
    val listed =
        entries.map { entry ->
            val first = entry.pages.first { it.number != null }
            entry.ayahs to indexOf.getValue(first.number to first.content.text)
        }
    val numbers = if (hasNumbers) numberedAyahs(listed, pages, quotations) else null
    val placed =
        (numbers?.items ?: listed)
            .sortedBy { (ayahs) -> ayahs.first() }
            .sortedBy { (_, page) -> page }
    val places =
        inOrder(placed.map { (ayahs, page) -> finder.find(ayahs.first(), page, numbers?.places?.get(ayahs.first())) })
    val found = mutableMapOf<AyahKey, Place>()
    placed.forEachIndexed { index, (ayahs) -> places[index]?.let { found[ayahs.first()] = it } }
    var last = Place(0, 0)
    return placed
        .mapIndexed { index, (ayahs, page) ->
            val first = ayahs.first()
            // A surah never reads the commentary on the one before it.
            val before = (first.ayah - 1 downTo 1).firstNotNullOfOrNull { found[AyahKey(first.surah, it)] }
            val at = places[index] ?: before ?: maxOf(last, Place(page, 0))
            found[first] = at
            last = maxOf(last, at)
            at to ayahs
        }.groupBy({ it.first }, { it.second })
        .map { (at, ayahs) -> Opening(ayahs.flatten().distinct().sorted(), at) }
        .sortedBy { it.at }
}
