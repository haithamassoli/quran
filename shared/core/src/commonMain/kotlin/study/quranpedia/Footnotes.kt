package com.haithamassoli.aywabayan.core.study.quranpedia

import com.haithamassoli.aywabayan.core.study.quranpedia.QuranpediaBook.FootnoteMark

/** Splits the foot of a page into its numbered notes, and what comes before the first number. */
internal fun splitNotes(raw: String): Pair<List<Note>, String?> {
    if (raw.isEmpty()) return emptyList<Note>() to null
    // The count starts again when two surahs, each with notes of its own, meet on a page.
    val rounds = mutableListOf(mutableListOf<Note>())
    val carried = StringBuilder()
    var last = 0
    var target = carried
    for (line in raw.lineSequence()) {
        // A note can hold numbered lines of its own, so the count has to go on.
        val start = noteStart(line)?.takeIf { it.numbers.first().isNextTo(last) }
        if (start != null) {
            if (last != 0 && start.numbers.first() == 1) rounds += mutableListOf<Note>()
            last = start.numbers.first()
            target = StringBuilder(line.substring(start.end).trim())
            for (number in start.numbers) rounds.last() += Note(number, target)
        } else {
            if (target.isNotEmpty()) target.append('\n')
            target.append(line)
        }
    }
    val notes = rounds.flatMap { round -> round.sortedBy { it.number } }
    return notes to carried.toString().trim(' ', '=', '\n').ifEmpty { null }
}

private fun Int.isNextTo(last: Int): Boolean = last == 0 || this == 1 || this - last in 1..MAX_SKIPPED

private class NoteStart(
    val numbers: List<Int>,
    val end: Int,
)

/** `(1)`, `. (1)`, `(1).`, `(1، 2)`, `(1) و (2)`, `(1- 3)`, `1 -` or `1 ` at the start of [line]. */
private fun noteStart(line: String): NoteStart? {
    val match = BRACKETED_NOTE.matchAt(line, 0) ?: BARE_NOTE.matchAt(line, 0) ?: return null
    val numbers =
        match.groupValues
            .drop(1)
            .filter { it.isNotEmpty() }
            .map(::number)
    return NoteStart(numbers, match.range.last + 1).takeIf { numbers.first() > 0 }
}

/** Puts each note where [body] refers to it; a note nothing refers to goes to the end of the page. */
internal fun insertNotes(
    body: String,
    notes: List<Note>,
    mark: FootnoteMark,
): String {
    if (notes.isEmpty()) return body.withoutLinks()
    val out = StringBuilder(body.length + notes.sumOf { it.text.length + 2 })
    val left = mutableListOf<Note>()
    var copied = 0
    var cursor = 0
    for (note in notes) {
        val found = findMark(body, note.number, cursor, mark)
        if (found == null) {
            left += note
            continue
        }
        cursor = found.last + 1
        // Inside a quotation or a heading the readers show the note's characters as they are: move it behind.
        val target = maxOf(outsideOf(body, cursor), copied)
        if (found.first >= copied) {
            out.append(body, copied, found.first)
            copied = cursor
        }
        if (target > copied) {
            out.append(body, copied, target)
            copied = target
        }
        out.appendNote(note)
    }
    out.append(body, copied, body.length)
    left.forEach { out.appendNote(it) }
    return out.toString().withoutLinks()
}

/** Without the marks no note was put at. Most pages have none, and the sign says so faster than the expression. */
private fun String.withoutLinks(): String = if (LINK in this) replace(LINK_MARK, "") else this

private fun StringBuilder.appendNote(note: Note) {
    val text = note.text.trim(' ', '=', '\n')
    if (text.isNotEmpty()) append(NOTE_OPEN).append(text).append(NOTE_CLOSE)
}

/** [at], or the first place behind it that is outside the quotation or heading [at] is in. */
private fun outsideOf(
    text: String,
    at: Int,
): Int =
    endOfHeading(text, at)
        ?: endOfQuote(text, at, QUOTE_OPEN, QUOTE_CLOSE)
        ?: endOfQuote(text, at, '{', '}')
        ?: at

private fun endOfHeading(
    text: String,
    at: Int,
): Int? {
    val isHeading = text.getOrNull(text.lastIndexOf('\n', at - 1) + 1) == '*'
    val end = if (isHeading) text.indexOf('\n', at) else -1
    return if (end < 0) null else end + 1
}

/** The place behind the quotation [at] is in, or null when it is in none. */
internal fun endOfQuote(
    text: String,
    at: Int,
    open: Char,
    close: Char,
): Int? {
    val end = text.indexOf(close, at)
    val before = text.lastIndexOf(open, at - 1)
    // Open before, and neither closed before nor opened again on the way to the closing sign.
    val isOpen = before >= 0 && text.lastIndexOf(close, at - 1) < before
    return if (end >= 0 && isOpen && text.indexOf(open, at) !in 0..end) end + 1 else null
}

private const val MAX_SKIPPED = 3
private val BRACKETED_NOTE =
    Regex("""[.:]?\s*[(\[«]([٠-٩0-9]{1,3})(?:\s*[-،,]\s*([٠-٩0-9]{1,3})|\)\s*و\s*\(([٠-٩0-9]{1,3}))?[)\]»][\s.:-]*""")
private val BARE_NOTE = Regex("""([٠-٩0-9]{1,3})(?:\s*[-.:]+\s*|\s+|(?=\p{L}))""")
private val LINK_MARK = Regex("$LINK[^$LINK\n]*$LINK")
