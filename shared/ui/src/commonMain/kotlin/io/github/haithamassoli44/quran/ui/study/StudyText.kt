package io.github.haithamassoli44.quran.ui.study

/** How a run of study text (tafsir, i'rab, word notes) is styled. */
internal enum class StudySpanKind {
    PLAIN,

    /** Words the source marks as key terms: `_..._` in المختصر. */
    EMPHASIS,

    /** A quotation from the Quran: `{...}` or `﴿...﴾` in the sources, always shown as `﴿...﴾`. */
    QURAN,
}

internal data class StudySpan(
    val text: String,
    val kind: StudySpanKind,
)

/**
 * Splits [raw] text of the data pack into styled runs.
 *
 * The sources carry light markup that must not reach the screen as is: الطبري and ابن كثير break lines with
 * `<br>`, المختصر wraps key terms in single underscores, and Quran quotations are wrapped in braces. A rule of
 * underscores (a footnote separator in السعدي) and unmatched brackets stay plain text.
 */
internal fun parseStudyText(raw: String): List<StudySpan> {
    val text = normalizeLineBreaks(raw)
    val spans = mutableListOf<StudySpan>()
    val plain = StringBuilder()

    fun flushPlain() {
        if (plain.isNotEmpty()) spans += StudySpan(plain.toString(), StudySpanKind.PLAIN)
        plain.clear()
    }

    var i = 0
    while (i < text.length) {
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
 * Whether [this] study text shows nothing once its markup is gone, e.g. a tafsir that is only `<br>` (seven
 * الطبري entries are). Spec 03 §4.14: such a text means there is no entry for the ayah.
 */
internal fun String.isEmptyStudyText(): Boolean = normalizeLineBreaks(this).isEmpty()

/** [raw] with `<br>` turned into line breaks, at most one blank line in a row, and no outer whitespace. */
private fun normalizeLineBreaks(raw: String): String =
    raw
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

internal const val QURAN_OPEN = '﴿'
internal const val QURAN_CLOSE = '﴾'
private val BREAK_TAG = Regex("""[ \t]*<br\s*/?>[ \t]*""", RegexOption.IGNORE_CASE)
private val EXTRA_BLANK_LINES = Regex("""\n[ \t]*\n(?:[ \t]*\n)+""")
