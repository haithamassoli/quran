package com.haithamassoli.aywabayan.ui.study

import androidx.compose.runtime.Immutable

/**
 * A study text parsed and cut into chunks, ready to style: built off the main thread, as the longest tafsirs run to
 * 170k characters, so that composition only applies colours and fonts ([styled]).
 *
 * A list shows each chunk as its own item ([cardParts]), so a long tafsir is laid out a chunk at a time instead of in
 * one measure pass over the whole text: a lazy list cannot skip any part of a single item.
 *
 * @property chunks the running text, in order. Shown one under the other, they read as the whole text.
 * @property footnotes the notes of the footnote markers, in marker order: note `i` belongs to marker `i + 1`.
 * @property segments where the segments a reader can highlight fall in [chunks]; only for a tafsir's text, which
 *   can be highlighted ([studyDocument]'s `segmented`).
 */
@Immutable
internal data class StudyDocument(
    val chunks: List<StudyChunk>,
    val footnotes: List<List<StudySpan>>,
    val segments: DocumentSegments? = null,
)

/**
 * A run of whole paragraphs of a study text (or, for a paragraph too long to lay out in one go, a run of whole
 * sentences of it).
 *
 * @property firstFootnote how many footnote markers come before this chunk, so its own markers carry on the
 *   numbering of the whole text.
 */
@Immutable
internal data class StudyChunk(
    val spans: List<StudySpan>,
    val firstFootnote: Int = 0,
)

/**
 * [raw] parsed ([parseStudyText]) and cut into chunks of about [chunkLength] characters. When [chunked] is false the
 * running text stays one chunk, for screens that lay the whole text out at once anyway. With [segmented], the
 * segments a reader can highlight are found and placed in the chunks too ([segmentDocument]), in the same pass off
 * the main thread.
 */
internal fun studyDocument(
    raw: String,
    chunked: Boolean = true,
    chunkLength: Int = CHUNK_LENGTH,
    longParagraph: Int = LONG_PARAGRAPH,
    segmented: Boolean = false,
): StudyDocument {
    val spans = parseStudyText(raw)
    val footnotes = spans.filter { it.kind == StudySpanKind.FOOTNOTE }.map { parseStudyText(it.text) }
    val chunks = if (chunked) chunkStudySpans(spans, chunkLength, longParagraph) else listOf(StudyChunk(spans))
    return StudyDocument(chunks, footnotes, if (segmented) segmentDocument(spans, chunks) else null)
}

/**
 * Cuts [spans] into chunks without changing how they read once stacked:
 * - A chunk ends only at a line break of plain text, and that one `\n` is dropped, since the next chunk starts on
 *   a new line anyway. A blank line between paragraphs thus stays as the empty first line of the next chunk; a
 *   chunk never ends on one, as a trailing line break is the case text layouts disagree on.
 * - Whole paragraphs are packed together up to [chunkLength] characters, so short ones do not each cost a list item.
 * - A paragraph longer than [longParagraph] is also cut after a sentence (`. ؟ ! ؛` and a space), in pieces of at
 *   least three quarters of it, leaving at least a quarter for the last piece. That cut starts a new line where the
 *   text had none, so it is kept for the few paragraphs that would otherwise be one long measure on their own.
 * - Nothing is cut inside a Quran quotation, a key term, a heading or a footnote marker: only plain runs are cut.
 */
internal fun chunkStudySpans(
    spans: List<StudySpan>,
    chunkLength: Int = CHUNK_LENGTH,
    longParagraph: Int = LONG_PARAGRAPH,
): List<StudyChunk> {
    val paragraphs = splitParagraphs(spans).flatMap { it.sentencePieces(longParagraph) }
    val chunks = mutableListOf<StudyChunk>()
    val current = mutableListOf<StudySpan>()
    // Counted apart from the spans: a blank line has none, and still needs its line break before the next paragraph.
    var piecesInChunk = 0
    var length = 0
    var footnotes = 0
    var lastBlank = false
    paragraphs.forEachIndexed { index, piece ->
        // A blank line goes with the paragraph after it, as a chunk does not end on one.
        val withNext = if (piece.isBlank) paragraphs.getOrNull(index + 1)?.length ?: 0 else 0
        val fits = length + piece.length + withNext <= chunkLength
        val endsChunk = piece.newSentence || (!fits && !lastBlank)
        if (piecesInChunk > 0 && endsChunk) {
            chunks += StudyChunk(current.toList(), footnotes)
            footnotes += current.count { it.kind == StudySpanKind.FOOTNOTE }
            current.clear()
            piecesInChunk = 0
            length = 0
        } else if (piecesInChunk > 0) {
            current += StudySpan("\n", StudySpanKind.PLAIN)
        }
        current += piece.spans
        piecesInChunk++
        length += piece.length
        lastBlank = piece.isBlank
    }
    if (piecesInChunk > 0 || chunks.isEmpty()) chunks += StudyChunk(current.toList(), footnotes)
    return chunks
}

/**
 * One paragraph of a study text, or a piece of one cut after a sentence ([newSentence]): what [chunkStudySpans]
 * packs into chunks.
 */
private class Paragraph(
    val spans: List<StudySpan>,
    val newSentence: Boolean = false,
) {
    val length: Int = spans.sumOf { it.text.length }

    val isBlank: Boolean get() = spans.all { it.kind == StudySpanKind.PLAIN && it.text.isBlank() }

    /** This paragraph, or its pieces when it is longer than [longParagraph] (see [chunkStudySpans]). */
    fun sentencePieces(longParagraph: Int): List<Paragraph> {
        if (length <= longParagraph) return listOf(this)
        val pieceLength = longParagraph * 3 / 4
        val lastPieceLength = longParagraph / 4
        val pieces = mutableListOf<Paragraph>()
        var current = mutableListOf<StudySpan>()
        var pieceSoFar = 0
        var consumed = 0
        for (span in spans) {
            if (span.kind != StudySpanKind.PLAIN) {
                current += span
                pieceSoFar += span.text.length
                consumed += span.text.length
                continue
            }
            var start = 0
            var i = 0
            while (i < span.text.length) {
                val sentenceEnd =
                    span.text[i] in SENTENCE_ENDS && span.text.getOrNull(i + 1)?.isWhitespace() == true
                val sizeSoFar = pieceSoFar + (i + 1 - start)
                val rest = length - consumed - (i + 1 - start)
                if (sentenceEnd && sizeSoFar >= pieceLength && rest >= lastPieceLength) {
                    current += StudySpan(span.text.substring(start, i + 1), StudySpanKind.PLAIN)
                    pieces += Paragraph(current, newSentence = pieces.isNotEmpty())
                    // The spaces after the sentence end only separated it from the next one, which now starts a line.
                    var next = i + 1
                    while (next < span.text.length && span.text[next].isWhitespace()) next++
                    consumed += next - start
                    current = mutableListOf()
                    pieceSoFar = 0
                    start = next
                    i = next
                } else {
                    i++
                }
            }
            if (start < span.text.length) {
                current += StudySpan(span.text.substring(start), StudySpanKind.PLAIN)
                pieceSoFar += span.text.length - start
                consumed += span.text.length - start
            }
        }
        if (current.isNotEmpty()) pieces += Paragraph(current, newSentence = pieces.isNotEmpty())
        return pieces
    }
}

/** [spans] cut at the line breaks of their plain runs, which are dropped; a quotation spanning lines stays whole. */
private fun splitParagraphs(spans: List<StudySpan>): List<Paragraph> {
    val paragraphs = mutableListOf<Paragraph>()
    var current = mutableListOf<StudySpan>()
    for (span in spans) {
        if (span.kind != StudySpanKind.PLAIN) {
            current += span
            continue
        }
        val lines = span.text.split('\n')
        lines.forEachIndexed { index, line ->
            if (index > 0) {
                paragraphs += Paragraph(current)
                current = mutableListOf()
            }
            if (line.isNotEmpty()) current += StudySpan(line, StudySpanKind.PLAIN)
        }
    }
    paragraphs += Paragraph(current)
    return paragraphs
}

/**
 * Characters packed into one chunk: about a screen and a half of tafsir text on a phone, so the list lays out little
 * more than it shows, without an item for every short paragraph.
 */
private const val CHUNK_LENGTH = 1_500

/**
 * A paragraph longer than this is also cut between sentences. High, because that cut shows as a line break the
 * source does not have, so that it falls only in the few paragraphs long enough (the longest has 25k characters) to
 * make one long measure on their own. The value is a judgement, not a measurement: time the layout of a chunk on a
 * release build before tuning it.
 */
private const val LONG_PARAGRAPH = 4_000

private const val SENTENCE_ENDS = ".؟!؛"

/**
 * One piece of a study text's card as a list shows it, one item each: a chunk of the running text, or a footnote
 * under it (the first one under a hairline).
 */
@Immutable
internal sealed interface StudyCardPart {
    /** Unique within its document, stable for the same text: part of the list keys. */
    val key: String

    data class Text(
        val chunk: StudyChunk,
        val index: Int,
    ) : StudyCardPart {
        override val key: String get() = "p$index"
    }

    /** The note of marker [number], counted from 1 over the whole text. */
    data class Footnote(
        val number: Int,
        val note: StudyChunk,
    ) : StudyCardPart {
        override val key: String get() = "n$number"
    }
}

/** The chunks of the running text, then the footnotes. */
internal fun StudyDocument.cardParts(): List<StudyCardPart> =
    chunks.mapIndexed { index, chunk -> StudyCardPart.Text(chunk, index) } +
        footnotes.mapIndexed { index, note -> StudyCardPart.Footnote(index + 1, StudyChunk(note)) }
