package com.haithamassoli.aywabayan.ui.study

import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits

/** How a run of study text (tafsir, i'rab, word notes) is styled. */
internal enum class StudySpanKind {
    PLAIN,

    /** Words the source marks as key terms: `_..._` in المختصر. */
    EMPHASIS,

    /** A quotation from the Quran: `{...}` or `﴿...﴾` in the sources, always shown as `﴿...﴾`. */
    QURAN,

    /**
     * A footnote: `¬...¥` in علوم السورة and السعدي. [StudySpan.text] is the note itself, which is not shown in the
     * running text: the reader sees a numbered marker there and the note under the text.
     */
    FOOTNOTE,

    /** A heading line: a whole line wrapped in asterisks, `*أسماؤها الاجتهادية*`, in علوم السورة. */
    HEADING,
}

internal data class StudySpan(
    val text: String,
    val kind: StudySpanKind,
)

/**
 * Splits [raw] text of the data pack into styled runs.
 *
 * The sources carry light markup that must not reach the screen as is: الطبري and ابن كثير break lines with
 * `<br>`, المختصر wraps key terms in single underscores, Quran quotations are wrapped in braces, footnotes in
 * `¬...¥`, and علوم السورة wraps heading lines in asterisks. A rule of underscores (a footnote separator in
 * السعدي) and unmatched brackets stay plain text; a footnote sign without its partner is dropped. ASCII digits
 * become Arabic-Indic digits, as the Surah app shows them.
 */
internal fun parseStudyText(raw: String): List<StudySpan> {
    // The texts are Arabic, so their numbers (ayah numbers, footnote pages) take Arabic-Indic digits.
    val text = normalizeLineBreaks(raw).withArabicIndicDigits()
    val spans = mutableListOf<StudySpan>()
    val plain = StringBuilder()

    fun flushPlain() {
        if (plain.isNotEmpty()) spans += StudySpan(plain.toString(), StudySpanKind.PLAIN)
        plain.clear()
    }

    var i = 0
    while (i < text.length) {
        val heading = headingEnd(text, i)
        if (heading != -1) {
            flushPlain()
            spans += StudySpan(text.substring(i + 1, heading).trim(), StudySpanKind.HEADING)
            i = heading + 1
            continue
        }
        if (text[i] == FOOTNOTE_OPEN || text[i] == FOOTNOTE_CLOSE) {
            val end = footnoteEnd(text, i)
            if (end != -1) {
                // The source puts a space before the sign; the marker sits right after the word it annotates.
                val trimmed = plain.trimEnd(' ', '\t')
                plain.setLength(trimmed.length)
                flushPlain()
                spans += StudySpan(text.substring(i + 1, end).trim(), StudySpanKind.FOOTNOTE)
                i = end + 1
            } else {
                i++
            }
            continue
        }
        val quote = quoteEnd(text, i)
        val emphasis = if (quote == -1) emphasisEnd(text, i) else -1
        when {
            quote != -1 -> {
                flushPlain()
                spans += StudySpan("$QURAN_OPEN${text.substring(i + 1, quote).trim()}$QURAN_CLOSE", StudySpanKind.QURAN)
                i = quote + 1
            }

            emphasis != -1 -> {
                flushPlain()
                spans += StudySpan(text.substring(i + 1, emphasis), StudySpanKind.EMPHASIS)
                i = emphasis + 1
            }

            else -> {
                plain.append(text[i++])
            }
        }
    }
    flushPlain()
    return spans
}

/**
 * [raw] with `<br>` and carriage returns turned into line breaks, at most one blank line in a row, and no outer
 * whitespace.
 */
private fun normalizeLineBreaks(raw: String): String =
    raw
        .replace(CARRIAGE_RETURN, "\n")
        .replace(BREAK_TAG, "\n")
        .replace(EXTRA_BLANK_LINES, "\n\n")
        .trim()

/** Index of the bracket closing a Quran quotation opened at [start], or `-1`. */
private fun quoteEnd(
    text: String,
    start: Int,
): Int {
    val close =
        when (text[start]) {
            '{' -> '}'
            QURAN_OPEN -> QURAN_CLOSE
            else -> return -1
        }
    val end = text.indexOf(close, start + 1)
    if (end <= start + 1) return -1
    // A second opening bracket before the closing one means the source is unbalanced; leave it alone.
    return if (text.indexOf(text[start], start + 1) in (start + 1) until end) -1 else end
}

/**
 * Index of the asterisk closing a heading line that starts at [start], or `-1`: the line must be `*text*` and
 * nothing else (surrounding spaces aside), so asterisks inside running text stay plain.
 */
private fun headingEnd(
    text: String,
    start: Int,
): Int {
    if (text[start] != '*') return -1
    val lineStart = text.lastIndexOf('\n', start - 1) + 1
    if (text.substring(lineStart, start).isNotBlank()) return -1
    val lineEnd = text.indexOf('\n', start).let { if (it == -1) text.length else it }
    val line = text.substring(start, lineEnd).trimEnd()
    val isHeading =
        line.length >= 3 && line.endsWith('*') && line.count { it == '*' } == 2 &&
            line.substring(1, line.length - 1).isNotBlank()
    return if (isHeading) start + line.length - 1 else -1
}

/** Index of the `¥` closing a footnote opened at [start], or `-1` when [start] is not a footnote's `¬`. */
private fun footnoteEnd(
    text: String,
    start: Int,
): Int {
    if (text[start] != FOOTNOTE_OPEN) return -1
    val end = text.indexOf(FOOTNOTE_CLOSE, start + 1)
    if (end == -1) return -1
    // A second `¬` first means this one is never closed.
    val nextOpen = text.indexOf(FOOTNOTE_OPEN, start + 1)
    return if (nextOpen in (start + 1) until end) -1 else end
}

/** Index of the underscore closing an emphasis opened at [start], or `-1`. Emphasis never spans lines. */
private fun emphasisEnd(
    text: String,
    start: Int,
): Int {
    if (text[start] != '_' || text.getOrNull(start - 1) == '_') return -1
    val first = text.getOrNull(start + 1) ?: return -1
    if (first == '_' || first.isWhitespace()) return -1
    var j = start + 2
    while (j < text.length && text[j] != '\n') {
        if (text[j] == '_') {
            val isSingle = text.getOrNull(j + 1) != '_'
            return if (isSingle && !text[j - 1].isWhitespace()) j else -1
        }
        j++
    }
    return -1
}

private const val FOOTNOTE_OPEN = '¬'
private const val FOOTNOTE_CLOSE = '¥'
internal val CARRIAGE_RETURN = Regex("""\r\n?""")
internal const val QURAN_OPEN = '﴿'
internal const val QURAN_CLOSE = '﴾'
private val BREAK_TAG = Regex("""[ \t]*<br\s*/?>[ \t]*""", RegexOption.IGNORE_CASE)
private val EXTRA_BLANK_LINES = Regex("""\n[ \t]*\n(?:[ \t]*\n)+""")

/**
 * `this` unless there is nothing in it to show, which means that there is no entry (spec 03 §4.14): only whitespace
 * and `<br>` tags, as in seven الطبري entries of the full pack, or the lone `-` the Surah app's database fills most
 * missing texts with (58k of them).
 *
 * The screens ask this of every text they may show, on the main thread and again with each change of their state, and
 * a text can run to 170k characters. So it is read only up to the first character that shows, which settles it.
 */
internal fun String?.present(): String? {
    val start = this?.contentStart() ?: return null
    val isNothing = start == length || (this[start] == '-' && trim() == MISSING_PLACEHOLDER)
    return if (isNothing) null else this
}

/** Where [this] begins to show something, past the whitespace and `<br>` tags it opens with; its length if nowhere. */
private fun String.contentStart(): Int {
    var i = 0
    while (i < length) {
        val tag = if (this[i] == '<') BREAK_TAG.matchAt(this, i) else null
        i =
            when {
                tag != null -> tag.range.last + 1
                this[i].isWhitespace() -> i + 1
                else -> break
            }
    }
    return i
}

private const val MISSING_PLACEHOLDER = "-"
