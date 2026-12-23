package com.haithamassoli.aywabayan.core.study.quranpedia

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs

/**
 * Splits the pages of [entries] at the lines the edition prints above its passages.
 *
 * An ayah reads the passage whose heading covers it. When [isSelective], any other ayah has no commentary: the
 * source still lists it, under the page it would be on. In a complete book the headings merely skipped it, so it
 * reads the piece the source has for it from another edition, and otherwise the passage before it.
 */
internal fun headingPassages(
    entries: List<Entry>,
    isSelective: Boolean,
    ayahText: (AyahKey) -> String?,
): List<Passage> {
    val pages = entries.printedPages()
    val starts = starts(entries, pages, isSelective, ayahText)
    val sections =
        starts.mapIndexed { index, start ->
            val from = if (index == 0) Place(0, 0) else start.at
            Section(start.heading, cut(pages, from, starts.getOrNull(index + 1)?.at ?: endOf(pages)))
        }
    val loose = entries.mapNotNull { assignReaders(it, sections, isSelective) }
    // An edition can come back to ayahs that already have a passage. That text belongs with the first one.
    val (read, unread) = sections.partition { it.readers.isNotEmpty() }
    for (section in unread) {
        val home = read.covering(section.heading.first) ?: read.nearest(section.heading.first) ?: continue
        home.text += "\n${section.text}"
    }
    return loose + read.map { Passage(it.readers.sorted(), it.text) }
}

/** Where every passage starts, in order. */
private fun starts(
    entries: List<Entry>,
    pages: List<Page>,
    isSelective: Boolean,
    ayahText: (AyahKey) -> String?,
): List<Start> {
    val headings = headings(entries, pages).map { Start(it.at, it) }
    if (isSelective) return headings.sortedBy { it.at }
    // المائدة has no headings in the edition of الثعلبي.
    val surahs = headings.mapTo(mutableSetOf()) { it.heading.first.surah }
    val bare = entries.filter { entry -> entry.isPrinted && entry.ayahs.none { it.surah in surahs } }
    val openings =
        openings(bare, pages, hasNumbers = false, ayahText)
            .map { Start(it.at, Heading(it.at, it.ayahs.first(), it.ayahs.last().ayah)) }
    return (headings + openings).sortedBy { it.at }
}

/** Gives each ayah of [entry] its section; those without one keep the entry's own pages, as a passage. */
private fun assignReaders(
    entry: Entry,
    sections: List<Section>,
    isSelective: Boolean,
): Passage? {
    val own = mutableListOf<AyahKey>()
    for (key in entry.ayahs) {
        val covering = sections.covering(key)
        val nearest = if (entry.isPrinted) sections.nearest(key) else null
        when {
            covering != null -> covering.readers += key
            isSelective -> Unit
            nearest != null -> nearest.readers += key
            else -> own += key
        }
    }
    return if (own.isEmpty()) null else Passage(own, joined(entry.pages))
}

private class Section(
    val heading: Heading,
    var text: String,
) {
    val readers = mutableListOf<AyahKey>()
}

private fun List<Section>.nearest(key: AyahKey): Section? =
    filter { it.heading.first.surah == key.surah && it.heading.first <= key }.maxByOrNull { it.heading.first }

private fun List<Section>.covering(key: AyahKey): Section? = filter { key.ayah <= it.heading.last }.nearest(key)

private class Start(
    val at: Place,
    val heading: Heading,
)

/** The heading of a passage, and the ayahs it names. */
private class Heading(
    val at: Place,
    val first: AyahKey,
    var last: Int,
)

/** The headings that open a passage; one that repeats part of the passage it stands in does not. */
private fun headings(
    entries: List<Entry>,
    pages: List<Page>,
): List<Heading> {
    val ayahsOn = mutableMapOf<BookPage?, MutableSet<AyahKey>>()
    for (entry in entries) {
        for (page in entry.pages) ayahsOn.getOrPut(page.number) { mutableSetOf() } += entry.ayahs
    }
    val headings = mutableListOf<Heading>()
    pages.forEachIndexed { index, page ->
        val text = page.content.text
        var start = 0
        while (start < text.length) {
            val end = text.indexOf('\n', start).let { if (it < 0) text.length else it }
            if (end - start <= HEADING_LENGTH) {
                val at = Place(index, start)
                val heading = heading(text.substring(start, end), at)
                val current = headings.lastOrNull()
                if (heading != null) {
                    if (current != null && current.isRepeatedBy(heading)) {
                        current.last = maxOf(current.last, heading.last)
                    } else if (ayahsOn.getValue(page.number).any { heading.isNear(it) }) {
                        headings += Heading(Place(index, sectionStart(text, start)), heading.first, heading.last)
                    }
                }
            }
            start = end + 1
        }
    }
    return headings
}

/** [at], or the start of a line such as `*فصل*` right above it. */
private fun sectionStart(
    text: String,
    at: Int,
): Int {
    if (at < 2 || text[at - 2] != '*') return at
    val line = text.lastIndexOf('\n', at - 2) + 1
    return if (text[line] == '*' && at - line <= HEADING_LENGTH && !text.startsWith("*سورة", line)) line else at
}

private fun Heading.isRepeatedBy(other: Heading): Boolean =
    other.first.surah == first.surah && other.first.ayah in first.ayah..last

/** A misprinted number would claim ayahs that are elsewhere in the book. */
private fun Heading.isNear(key: AyahKey): Boolean =
    if (key.surah == first.surah) key.ayah in first.ayah - NEAR..last + NEAR else key.surah == first.surah - 1

private fun heading(
    line: String,
    at: Place,
): Heading? {
    // Most lines are not a heading, and the prefix says so faster than the expression.
    val match = (if (line.startsWith("*سورة")) HEADING.matchEntire(line) else null) ?: return null
    val (surah, from, to) = match.destructured
    return AyahKey.of(number(surah), number(from))?.let { first ->
        val last = if (to.isEmpty()) first.ayah else number(to)
        Heading(at, first, last.coerceIn(first.ayah, Surahs.ayahCount(first.surah)))
    }
}

private val HEADING =
    Regex("""\*سورة\s+[^():]+\(([٠-٩0-9]{1,3})\)\s*:\s*\S+\s+([٠-٩0-9]{1,3})(?:\s+\S+\s+([٠-٩0-9]{1,3}))?\*""")
private const val NEAR = 12
