package com.haithamassoli.aywabayan.core.study

import com.haithamassoli.aywabayan.core.text.withAsciiDigits

// The unit a reader highlights or annotates in a tafsir: a segment, about a clause long. Whole sentences are too
// coarse for these texts: an entry of المختصر is often one 550-character sentence of commas, and البغوي has almost no
// punctuation at all. A highlight spans one segment or a run of neighbouring ones, and is found again by the segments'
// text (segmentKey), so an edit of the source elsewhere in the entry does not move it.
//
// The same rules run on Android, iOS and the web (through @aywabayan/core), each over its own parse of the source
// markup: the running text of one entry, Quran quotations as `﴿…﴾`, footnote markers left out.

/**
 * The segments of [text], in order, each as its character range without the whitespace around it:
 * - a line break always ends a segment, and a blank line makes none;
 * - so does `.`, `؟`, `!`, `؛` or `?` followed by whitespace or the end ([STRONG_ENDS]), after any closing quotes or
 *   brackets that follow it («…!» ثلاثًا); a dot of an ellipsis (`...`, `. . .`, the hemistich break of a verse of
 *   poetry) ends nothing;
 * - `،`, `,` or `:` followed by whitespace ends one only when it has [MIN_WEAK_SEGMENT] characters already, so that
 *   «قال:» or a short list item is not a segment of its own;
 * - a segment that runs past [MAX_SEGMENT] characters without a break ends at the next whitespace;
 * - nothing ends inside a Quran quotation (`﴿…﴾` or `{…}`, when closed), however long or multi-line;
 * - a piece with no letter or digit (a rule of underscores) is no segment.
 */
fun studySegments(text: String): List<IntRange> = Segmenter(text).segments()

private class Segmenter(
    private val text: String,
) {
    private val quoted = quotedCharacters(text)
    private val segments = mutableListOf<IntRange>()
    private var start = -1

    fun segments(): List<IntRange> {
        var i = 0
        while (i < text.length) {
            if (start == -1 && !text[i].isWhitespace()) start = i
            i = if (start == -1 || quoted[i]) i + 1 else step(i)
        }
        if (start != -1) close(text.length)
        return segments
    }

    /** Ends the segment at [i] if a break falls there; returns where to read on. */
    private fun step(i: Int): Int {
        val char = text[i]
        // Where a sentence end would close the segment: after the closing quotes that follow it, if a space follows.
        var after = i + 1
        while (after < text.length && text[after] in CLOSERS) after++
        val endsWord = after == text.length || text[after].isWhitespace()
        val endsHere =
            endsWord &&
                (
                    (char in STRONG_ENDS && !text.isEllipsisDot(i)) ||
                        (char in WEAK_ENDS && after - start >= MIN_WEAK_SEGMENT)
                )
        when {
            endsHere -> close(after)
            char == '\n' -> close(i)
            char.isWhitespace() && i - start >= MAX_SEGMENT -> close(i)
            else -> return i + 1
        }
        return if (endsHere) after else i + 1
    }

    private fun close(end: Int) {
        var last = end - 1
        while (last >= start && text[last].isWhitespace()) last--
        if ((start..last).any { text[it].isLetterOrDigit() }) segments += start..last
        start = -1
    }
}

/** Whether the `.` at [index] belongs to an ellipsis: the next character on either side, spaces skipped, is a dot. */
private fun String.isEllipsisDot(index: Int): Boolean {
    if (this[index] != '.') return false
    var before = index - 1
    while (before >= 0 && this[before] == ' ') before--
    var after = index + 1
    while (after < length && this[after] == ' ') after++
    return getOrNull(before) == '.' || getOrNull(after) == '.'
}

/**
 * [text] reduced to what identifies a segment when the source is edited or laid out again: no whitespace, no
 * tatweel, no quotation brackets, ASCII digits. The key of a run of segments is the concatenation of their keys.
 */
fun segmentKey(text: String): String =
    buildString(text.length) {
        for (char in text.withAsciiDigits()) {
            if (!char.isWhitespace() && char != TATWEEL && char !in QUOTE_BRACKETS) append(char)
        }
    }

/**
 * Where a highlight of [count] segments that started at segment [start] and read [key] ([segmentKey] of its text) is
 * now, given the [keys] of the entry's segments, or `null` when it cannot be told: the passage is gone or changed, or
 * it now reads the same in several places. The highlight is then kept apart, never moved somewhere it might not
 * belong. It is found
 * - at [start] when the text there still reads the same;
 * - else at the one run of segments that reads the same;
 * - else, of several, at the one between the same neighbours: the segment [before] it and the one [after] it, by
 *   key, empty at the start or end of the entry. الطبري repeats «وبنحو الذي قلنا في ذلك قال أهل التأويل.» five times in
 *   one entry, so a note must not slide from one to another.
 */
fun resolveSegments(
    keys: List<String>,
    start: Int,
    count: Int,
    key: String,
    before: String,
    after: String,
): Int? {
    val valid = count >= 1 && key.isNotEmpty() && count <= keys.size

    fun readsAt(index: Int): Boolean {
        var offset = 0
        for (k in index until index + count) {
            val part = keys[k]
            if (!key.startsWith(part, offset)) return false
            offset += part.length
        }
        return offset == key.length
    }

    fun between(index: Int) =
        keys.getOrNull(index - 1).orEmpty() == before && keys.getOrNull(index + count).orEmpty() == after
    return when {
        !valid -> {
            null
        }

        start in 0..keys.size - count && readsAt(start) -> {
            start
        }

        else -> {
            (0..keys.size - count).filter(::readsAt).let { found ->
                found.singleOrNull()
                    ?: found.singleOrNull(::between)
            }
        }
    }
}

/**
 * Marks the characters inside a closed Quran quotation, brackets included. An opening bracket that is never closed
 * stays plain text: a later opening bracket takes its place, so one stray `{` cannot swallow the rest of the entry.
 */
private fun quotedCharacters(text: String): BooleanArray {
    val quoted = BooleanArray(text.length)
    var open = -1
    for (i in text.indices) {
        when (text[i]) {
            '﴿', '{' -> {
                open = i
            }

            '﴾', '}' -> {
                if (open != -1) {
                    quoted.fill(true, open, i + 1)
                    open = -1
                }
            }
        }
    }
    return quoted
}

private const val STRONG_ENDS = ".؟!؛?"
private const val WEAK_ENDS = "،,:"
private const val QUOTE_BRACKETS = "﴿﴾{}"

/** Closing quotes and brackets that may follow a sentence end before the space: `!»`, `.)`, `؟"`. */
private const val CLOSERS = "»\")]'”’"
private const val TATWEEL = 'ـ'

/** Characters a segment needs before a comma or colon may end it: about four Arabic words. */
internal const val MIN_WEAK_SEGMENT = 24

/** Characters after which a segment without punctuation ends at the next word: about three lines on a phone. */
internal const val MAX_SEGMENT = 240
