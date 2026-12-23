package com.haithamassoli.aywabayan.core.study.quranpedia

/**
 * A page of a dump as study text, the light markup every reader of the app already shows (`﴿…﴾` for a quotation,
 * `*…*` alone on a line for a heading, `¬…¥` for a footnote). [carriedNote] is the start of its footnotes when it
 * belongs to the last note of the page before.
 */
internal class PageText(
    val text: String,
    val carriedNote: String?,
)

/** A numbered footnote. Two numbers can share one text. */
internal class Note(
    val number: Int,
    val text: StringBuilder,
)

/** Converts the HTML of [html]. Written as one pass over the characters: a book has up to 18 million of them. */
internal fun pageText(
    html: String,
    book: QuranpediaBook,
): PageText {
    val parts = PageHtml(html).read()
    val (notes, carried) = splitNotes(parts.notes)
    val body = if (book.hasRunningHeads) withoutRunningHeads(parts.body) else parts.body
    return PageText(insertNotes(body, notes, book.footnotes), carried)
}

internal const val NOTE_OPEN = '¬'
internal const val NOTE_CLOSE = '¥'
internal const val QUOTE_OPEN = '﴿'
internal const val QUOTE_CLOSE = '﴾'

/** The longest line that can be a heading. */
internal const val HEADING_LENGTH = 110

/** A private-use character on both sides of a number that was a link to a footnote. */
internal const val LINK = '\uE002'
