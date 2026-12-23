package com.haithamassoli.aywabayan.core.study.quranpedia

/** Separates the text of a page from its footnotes, and its tags from both. */
internal class PageHtml(
    private val html: String,
) {
    private val body = StringBuilder(html.length)
    private val notes = StringBuilder()
    private var out = body

    class Parts(
        val body: String,
        val notes: String,
    )

    fun read(): Parts {
        var i = 0
        while (i < html.length) {
            val char = html[i]
            when {
                char == '<' && isTag(i) -> {
                    i = tag(i)
                }

                char == '&' -> {
                    i = entity(i)
                }

                char == '\r' || char == '\n' -> {
                    newline()
                    i++
                }

                char.isWhitespace() -> {
                    space()
                    i++
                }

                // They would open or close a footnote. No dump has them today.
                char == NOTE_OPEN || char == NOTE_CLOSE -> {
                    i++
                }

                else -> {
                    out.append(html[i++])
                }
            }
        }
        var text = finishLines(body)
        // فتح البيان puts its notes under a rule instead of in an element of their own.
        val rule = text.lastIndexOf(RULE)
        if (rule >= 0 && notes.isEmpty()) {
            notes.append(text.substring(rule).trimStart('_', '\n', ' '))
            text = text.substring(0, rule).trimEnd()
        }
        return Parts(text, finishLines(notes.toString().replace(ILLEGIBLE, "")))
    }

    private fun isTag(at: Int): Boolean {
        val next = html.getOrNull(at + 1) ?: return false
        return next == '/' || next in 'a'..'z' || next in 'A'..'Z'
    }

    private fun newline() {
        while (out.isNotEmpty() && out.last() == ' ') out.setLength(out.length - 1)
        // `<strong>` often opens at the end of the line before the one it marks.
        val opened = out.isNotEmpty() && out.last() == HEADING_OPEN
        if (opened) out.setLength(out.length - 1)
        if (out.isNotEmpty() && out.last() != '\n') out.append('\n')
        if (opened) out.append(HEADING_OPEN)
    }

    private fun space() {
        val last = out.lastOrNull()
        if (last != null && last !in NO_SPACE_BEHIND) out.append(' ')
    }

    private fun entity(at: Int): Int {
        val (name, char) = ENTITIES.firstOrNull { html.startsWith(it.first, at) } ?: ("&" to '&')
        if (char == ' ') space() else out.append(char)
        return at + name.length
    }

    private fun tag(at: Int): Int {
        val end = html.indexOf('>', at)
        if (end < 0) return html.length
        val isClosing = html[at + 1] == '/'
        val tag = html.substring(if (isClosing) at + 2 else at + 1, end)
        val name = tag.takeWhile { it != ' ' && it != '/' }.lowercase()
        val next = if (isClosing) null else element(name, tag, end)
        when {
            next != null -> Unit
            isClosing -> close(name)
            else -> open(name, tag)
        }
        return next ?: (end + 1)
    }

    /** Reads the elements that are not text of the book; returns where they end, or null for any other. */
    private fun element(
        name: String,
        tag: String,
        end: Int,
    ): Int? {
        val isNote = name == "a" && FOOTNOTE in tag
        // «نص مكرر لاشتراكه مع الآية ١٢١»: the reader shows which ayahs a passage covers itself.
        val isNotice = name == "span" && "d-block" in tag
        val closing = "</$name>"
        val close = if (isNote || isNotice) html.indexOf(closing, end) else -1
        if (close < 0) return null
        if (isNote) out.append(LINK).append(html.substring(end + 1, close).trim('(', ')', ' ')).append(LINK)
        return close + closing.length
    }

    private fun open(
        name: String,
        tag: String,
    ) {
        when (name) {
            in LINES, "tr" -> {
                newline()
            }

            "td" -> {
                // The two halves of a line of verse.
                if (out.isNotEmpty() && out.last() != '\n') out.append(HALF_LINE)
            }

            "div" -> {
                newline()
                out = if (FOOTNOTES in tag) notes else body
            }

            "strong" -> {
                out.append(HEADING_OPEN)
            }

            else -> {
                if (name.startsWith(HEADING_TAG)) {
                    newline()
                    out.append(HEADING_OPEN)
                }
            }
        }
    }

    private fun close(name: String) {
        when (name) {
            in LINES -> {
                newline()
            }

            "div" -> {
                newline()
                out = body
            }

            "strong" -> {
                out.append(HEADING_CLOSE)
            }

            else -> {
                if (name.startsWith(HEADING_TAG)) {
                    out.append(HEADING_CLOSE)
                    newline()
                }
            }
        }
    }
}

private fun finishLines(raw: CharSequence): String =
    raw
        .lineSequence()
        .map(::finishLine)
        .filter { it.isNotEmpty() }
        .joinToString("\n")

/** Decides whether a marked run is a heading: one that is a whole line, short, and not a quotation. */
private fun finishLine(raw: String): String {
    val line = raw.trim()
    val plain = line.filterNot { it == HEADING_OPEN || it == HEADING_CLOSE }
    val text = plain.trim().withoutBracket()
    val isWhole = line.startsWith(HEADING_OPEN) && line.endsWith(HEADING_CLOSE)
    return if ((isWhole || text.startsWith("سورة ")) && text.isHeading()) "*$text*" else text
}

/** What the edition prints in brackets above a passage, at times behind «القول في تأويل قوله تعالى:». */
private fun String.withoutBracket(): String {
    val at = if (length <= HEADING_LENGTH && endsWith(']')) indexOf("[سورة ") else -1
    return if (at < 0) this else substring(at + 1, length - 1)
}

private fun String.isHeading(): Boolean =
    length in 1..HEADING_LENGTH && none { it == '*' || it == '«' || it == QUOTE_OPEN || it == '{' || it == LINK }

// Private-use characters stand for tags until the whole line is known.
private const val HEADING_OPEN = '\uE000'
private const val HEADING_CLOSE = '\uE001'
private const val NO_SPACE_BEHIND = " \n$HEADING_OPEN"

private val LINES = setOf("br", "p", "table", "hr")

// The dumps turn every digit to Arabic, those of `<h5>` included.
private const val HEADING_TAG = 'h'
private const val FOOTNOTES = "foot-notes"
private const val FOOTNOTE = "foot-note"
private const val HALF_LINE = " ... "
private const val RULE = "\n______"

// In the text it stands for a word the editors could not read. In their notes it stands for nothing.
private const val ILLEGIBLE = "[.....]"
private val ENTITIES = listOf("&nbsp;" to ' ', "&quot;" to '"', "&amp;" to '&', "&lt;" to '<', "&gt;" to '>')
