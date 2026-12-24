package com.haithamassoli.aywabayan.core.tafsirsearch

import com.haithamassoli.aywabayan.core.study.segmentKey
import com.haithamassoli.aywabayan.core.study.studySegments
import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits

// What the search of the tafsirs finds is a passage: a run of the segments a reader can highlight (studySegments), a
// screenful at most. الطبري alone has entries of 170k characters, so an ayah is no answer to «where».

/**
 * [raw] tafsir text as it reads on the screen, without the markup of the sources: line breaks written `<br>`, key
 * terms between underscores, heading lines between asterisks and the footnotes, which name manuscripts and pages.
 *
 * The screens parse the markup themselves, to style it. A passage is found again there by the letters of a segment
 * ([segmentKey]), so the two readings may differ in spaces and brackets, never in words (TafsirSearchPlacesTest in shared/ui).
 */
fun tafsirPlainText(raw: String): String = PlainText(raw).read()

private class PlainText(
    private val raw: String,
) {
    private val out = StringBuilder(raw.length)

    fun read(): String {
        var i = 0
        while (i < raw.length) i = step(i)
        return out.toString().withArabicIndicDigits().trim()
    }

    /** Reads the character at [i], or the mark that starts there; returns where to read on. */
    private fun step(i: Int): Int =
        when (raw[i]) {
            '<' -> {
                lineBreak(i)
            }

            FOOTNOTE_OPEN -> {
                footnote(i)
            }

            else -> {
                character(raw[i], i)
                i + 1
            }
        }

    private fun character(
        char: Char,
        i: Int,
    ) {
        when (char) {
            FOOTNOTE_CLOSE -> {}

            '\r' -> {
                if (raw.getOrNull(i + 1) != '\n') out.append('\n')
            }

            '{' -> {
                out.append('﴿')
            }

            '}' -> {
                out.append('﴾')
            }

            else -> {
                if (!isMark(char, i)) out.append(char)
            }
        }
    }

    /** A single underscore marks a key term, where a rule of them separates; an asterisk ends a heading line. */
    private fun isMark(
        char: Char,
        i: Int,
    ): Boolean =
        when (char) {
            '_' -> raw.getOrNull(i - 1) != '_' && raw.getOrNull(i + 1) != '_'
            '*' -> isLineEdge(i)
            else -> false
        }

    private fun lineBreak(i: Int): Int {
        val end = if (raw.startsWith("<br", i, ignoreCase = true)) raw.indexOf('>', i) else -1
        out.append(if (end == -1) '<' else '\n')
        return if (end == -1) i + 1 else end + 1
    }

    /** Leaves out the note that opens at [i] with the space before it; a sign never closed, alone. */
    private fun footnote(i: Int): Int {
        val end = raw.indexOf(FOOTNOTE_CLOSE, i)
        val next = raw.indexOf(FOOTNOTE_OPEN, i + 1)
        if (end == -1 || next in i..end) return i + 1
        var length = out.length
        while (length > 0 && (out[length - 1] == ' ' || out[length - 1] == '\t')) length--
        out.setLength(length)
        return end + 1
    }

    private fun isLineEdge(index: Int): Boolean {
        var before = index - 1
        while (before >= 0 && raw[before] == ' ') before--
        var after = index + 1
        while (after < raw.length && raw[after] == ' ') after++
        return before < 0 || after == raw.length || raw[before] == '\n' || raw[after] == '\n' || raw[after] == '\r'
    }
}

/**
 * [text] ([tafsirPlainText]) cut into passages of about [PASSAGE_LENGTH] characters at the ends of its segments. A text
 * a little longer than one passage stays whole, so that none ends up a line long. The passages' numbers are kept in
 * the indexes: like the words, a change here needs a new [TafsirIndex.FORMAT].
 */
internal fun tafsirPassages(text: String): List<IntRange> {
    val segments = studySegments(text)
    val longest = if (text.length <= WHOLE_LENGTH) WHOLE_LENGTH else PASSAGE_LENGTH
    val passages = mutableListOf<IntRange>()
    for (segment in segments) {
        val open = passages.lastOrNull()
        if (open == null || segment.last - open.first >= longest) {
            passages += segment
        } else {
            passages[passages.lastIndex] = open.first..segment.last
        }
    }
    return passages
}

/**
 * What a result shows of its passage.
 *
 * @property text a line or three of the tafsir, on one line, cut between words.
 * @property highlights the words of [text] that were looked for, as character ranges.
 * @property cutStart whether the passage goes on before [text], and [cutEnd] after it.
 * @property segment the letters ([segmentKey]) of the segment the match is in, by which the tafsir screen finds the
 *   place again; `null` when nothing of the passage matched.
 */
class TafsirSnippet(
    val text: String,
    val highlights: List<IntRange>,
    val cutStart: Boolean,
    val cutEnd: Boolean,
    val segment: String?,
)

/**
 * The snippet of passage [passage] of the entry [raw], around the words [query] found there: the window of about
 * [length] characters with the most different ones. Without any, the start of the passage. `null` when the entry has
 * no such passage any more (the book was replaced after it was indexed).
 */
fun tafsirSnippet(
    raw: String,
    passage: Int,
    query: TafsirQuery,
    length: Int = SNIPPET_LENGTH,
): TafsirSnippet? {
    val whole = tafsirPlainText(raw)
    val range = tafsirPassages(whole).getOrNull(passage) ?: return null
    val text = whole.substring(range.first, range.last + 1)
    val words = searchWords(text)
    val matches = query.matchesIn(words)
    val window = bestWindow(words, matches, length)
    val from = if (words.isEmpty()) 0 else words[window.first].start.takeIf { window.first > 0 } ?: 0
    val to = if (window.last >= words.lastIndex) text.length else words[window.last].end
    val shown = matches.filter { it in window }
    val segment =
        shown.firstOrNull()?.let { word ->
            studySegments(text).firstOrNull { words[word].start in it }?.let { segmentKey(text.substring(it)) }
        }
    return TafsirSnippet(
        // One character for one, so the highlights keep their places.
        text = text.substring(from, to).replace('\n', ' '),
        highlights = shown.map { words[it].start - from..<words[it].end - from },
        cutStart = from > 0 || passage > 0,
        cutEnd = to < text.length,
        segment = segment,
    )
}

/** The run of [words] that fits in [length] characters and holds the most different stems among [matches]. */
private fun bestWindow(
    words: List<SearchWord>,
    matches: List<Int>,
    length: Int,
): IntRange {
    fun endFrom(first: Int): Int {
        var last = first
        while (last < words.lastIndex && words[last + 1].end - words[first].start <= length) last++
        return last
    }
    // maxBy keeps the first of equals, so the earliest mention wins a tie.
    val first =
        matches.maxByOrNull { start ->
            val end = endFrom(start)
            matches.filter { it in start..end }.distinctBy { words[it].stem }.size
        } ?: return 0..if (words.isEmpty()) -1 else endFrom(0)
    // A few words before the match, so that it does not open the line. Near the end, as many as fill the window.
    val last = endFrom(first)
    val lead = if (last == words.lastIndex) length - (words[last].end - words[first].start) else LEAD_IN
    var start = first
    while (start > 0 && words[first].start - words[start - 1].start <= lead) start--
    return start..endFrom(start).coerceAtLeast(first)
}

private const val FOOTNOTE_OPEN = '¬'
private const val FOOTNOTE_CLOSE = '¥'
private const val PASSAGE_LENGTH = 700
private const val WHOLE_LENGTH = 980
private const val SNIPPET_LENGTH = 200
private const val LEAD_IN = 40
