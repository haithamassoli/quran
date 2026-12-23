package com.haithamassoli.aywabayan.core.study.quranpedia

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.quranpedia.QuranpediaBook.Layout

/**
 * Turns a dump of الموسوعة القرآنية into passages the readers of the app can show, the same way on every platform.
 *
 * [feed] it the unpacked file piece by piece, then take the [chapters]. Only the pages' text is kept in memory,
 * never the file. [ayahText] gives the words of an ayah and is only asked for where no heading separates the
 * passages. An ayah whose words are not found reads the passage of the ayah before it.
 */
class QuranpediaImport(
    private val book: QuranpediaBook,
    private val ayahText: (AyahKey) -> String?,
) {
    private val reader = DumpReader(::addEntry)
    private val entries = mutableListOf<Entry>()

    /** @throws InvalidDumpException when the bytes are not those of a dump. */
    fun feed(
        bytes: ByteArray,
        count: Int = bytes.size,
    ) = reader.feed(bytes, count)

    /**
     * The surahs the book covers, in order. Call it once, after the last [feed].
     *
     * @throws InvalidDumpException when the file ended early.
     */
    fun chapters(): List<TafsirChapter> {
        reader.finish()
        dropContents()
        // The dump lists surah 10 before surah 2.
        entries.sortBy { it.ayahs.first() }
        moveFrontMatter()
        val passages =
            when (book.layout) {
                Layout.Entries -> entries.map { Passage(it.ayahs, joined(it.pages)) }
                Layout.Headings -> headingPassages(entries, book.isSelective, ayahText)
                Layout.Openings -> openingPassages(entries, book.hasAyahNumbers, ayahText)
            }
        entries.clear()
        return passages
            .sortedBy { it.ayahs.first() }
            .withTitlesMoved()
            .filter { it.text.isNotBlank() }
            .groupBy { it.ayahs.first().surah }
            .toList()
            .sortedBy { it.first }
            .map { (surah, own) -> chapter(surah, own) }
    }

    private fun addEntry(entry: DumpEntry) {
        val pages =
            entry.content.mapNotNull { page ->
                val number = page.number
                if (number != null && number !in book.pages) return@mapNotNull null
                val text = pageText(page.text, book)
                if (text.text.isEmpty() && text.carriedNote == null) null else Page(number, text)
            }
        if (pages.isNotEmpty()) entries += Entry(entry.ayahs, pages)
    }

    /** Takes out the table of contents that closes a volume, and everything after it in that volume. */
    private fun dropContents() {
        val contents = mutableMapOf<Int, Int>()
        for (page in entries.flatMap { it.pages }) {
            val (part, number) = page.number ?: continue
            if (CONTENTS.matchesAt(page.content.text, 0)) contents[part] = minOf(number, contents[part] ?: number)
        }
        if (contents.isEmpty()) return
        for (index in entries.indices) {
            val entry = entries[index]
            val kept =
                entry.pages.filter {
                    it.number == null ||
                        it.number.page < (contents[it.number.part] ?: Int.MAX_VALUE)
                }
            entries[index] = Entry(entry.ayahs, kept)
        }
        entries.removeAll { it.pages.isEmpty() }
    }

    /** The source lists what stands before the first ayah under one of the last ayahs. */
    private fun moveFrontMatter() {
        val opening = entries.firstOrNull() ?: return
        val start = opening.pages.first().number ?: return
        val front = mutableListOf<Page>()
        for (index in 1..entries.lastIndex) {
            val (before, own) = entries[index].pages.partition { it.number != null && it.number < start }
            if (before.isEmpty()) continue
            front += before
            entries[index] = Entry(entries[index].ayahs, own.ifEmpty { entries[index - 1].pagesFor(entries[index]) })
        }
        val pages = front.distinctBy { it.number }.sortedBy { it.number }
        entries[0] = Entry(opening.ayahs, pages + opening.pages)
        entries.removeAll { it.pages.isEmpty() }
    }

    private fun chapter(
        surah: Int,
        own: List<Passage>,
    ): TafsirChapter {
        val passages = linkedMapOf<Int, String>()
        val verses = linkedMapOf<Int, Int>()
        for (passage in own) {
            val first = passage.ayahs.first().ayah
            // Two passages can start at one ayah when an edition returns to it.
            val before = passages[first]
            val shared =
                passages.entries
                    .lastOrNull()
                    ?.takeIf { it.value == passage.text }
                    ?.key
            if (shared == null) passages[first] = if (before == null) passage.text else "$before\n${passage.text}"
            for (key in passage.ayahs) if (key.ayah !in verses) verses[key.ayah] = shared ?: first
        }
        return TafsirChapter(surah, passages, verses)
    }
}

/** Ayahs of the source and the pages it gives them. */
internal class Entry(
    val ayahs: List<AyahKey>,
    val pages: List<Page>,
) {
    /** The pieces from another edition have no page number and stand apart from the printed text. */
    val isPrinted: Boolean get() = pages.first().number != null
}

internal class Page(
    val number: BookPage?,
    val content: PageText,
)

internal class Passage(
    val ayahs: List<AyahKey>,
    val text: String,
)

/** What [next] reads when the source gives it no page of the commentary: those of the ayahs before it in its surah. */
private fun Entry.pagesFor(next: Entry): List<Page> =
    if (ayahs.last().surah == next.ayahs.first().surah) pages else emptyList()

/** The printed pages in order, each once: a page can be listed under the ayahs of two entries. */
internal fun List<Entry>.printedPages(): List<Page> =
    asSequence()
        .flatMap { it.pages }
        .filter { it.number != null }
        .sortedBy { it.number }
        .distinctBy { it.number to it.content.text }
        .toList()

internal fun joined(pages: List<Page>): String =
    StringBuilder()
        .apply {
            pages.forEach { appendPage(it.content) }
        }.toString()

/** Adds a page, on a line of its own only when the page before ended a sentence. */
internal fun StringBuilder.appendPage(
    page: PageText,
    from: Int = 0,
    to: Int = page.text.length,
) {
    if (from == 0 && page.carriedNote != null) carryNote(page.carriedNote)
    val text = page.text.substring(from, to).trim('\n', ' ')
    if (text.isEmpty()) return
    val last = lastTextChar()
    if (last != null) append(if (last in SENTENCE_END || text.startsWith('*')) '\n' else ' ')
    append(text)
}

/** The last character that is not part of a footnote. */
private fun StringBuilder.lastTextChar(): Char? {
    var i = length - 1
    while (i >= 0 && this[i] == NOTE_CLOSE) i = lastIndexOf(NOTE_OPEN.toString(), i) - 1
    return getOrNull(i)
}

/**
 * The end of a footnote that did not fit on its page: it belongs to the last note added. A passage that starts on
 * this page leaves it to the passage before.
 */
private fun StringBuilder.carryNote(rest: String) {
    val close = lastIndexOf(NOTE_CLOSE.toString())
    if (close >= 0) {
        insert(close, " $rest")
    } else if (isNotEmpty()) {
        append(NOTE_OPEN).append(rest).append(NOTE_CLOSE)
    }
}

private val CONTENTS = Regex("""\*?(?:محتوى الجزء|فهرس الجزء|فهرس الموضوعات)""")
private const val SENTENCE_END = ".:؟!۔*﴾»؛"
