package com.haithamassoli.aywabayan.ui.study

import androidx.compose.runtime.Immutable
import com.haithamassoli.aywabayan.core.study.segmentKey
import com.haithamassoli.aywabayan.core.study.studySegments
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.traceSection

// Where the segments a reader highlights (shared/core studySegments) fall in the text on screen. The segments are cut
// from the entry's canonical running text, the same on every layout: its parsed spans end to end, Quran quotations
// with their ornate brackets, footnotes contributing nothing. The screen shows something else: the text cut into
// chunks (StudyChunks.kt) that drop the line break or the spaces at each cut, footnote markers «(٣)» where the notes
// were, and, once the Hafs font is loaded, quotations spelled for it (forHafs), which can be shorter. So each
// segment is projected onto the offsets of every chunk's styled string it falls in, once, off the main thread, with
// the document; a tap or a highlight then looks its segment up by offset instead of measuring anything.

/**
 * The segments of a study text's running text and where they show.
 *
 * @property text the canonical running text the segments are ranges of.
 * @property keys `segmentKey` of each segment, which finds a highlight again ([resolveSegments][com.haithamassoli.aywabayan.core.study.resolveSegments]).
 * @property chunks the pieces of segments in each chunk of the document, in chunk order.
 */
@Immutable
internal class DocumentSegments(
    val text: String,
    private val starts: IntArray,
    private val ends: IntArray,
    val keys: List<String>,
    val chunks: List<ChunkSegments>,
) {
    val count: Int get() = starts.size

    /**
     * The text of [count] segments from [first], as the reader reads it: their canonical text with each run of
     * whitespace, line breaks included, made one space.
     */
    fun quote(
        first: Int,
        count: Int,
    ): String = text.substring(starts[first], ends[first + count - 1]).replace(WHITESPACE_RUN, " ")

    // Made from the text alone, so two made from the same text are the same: a document is compared by its text.
    override fun equals(other: Any?): Boolean =
        other is DocumentSegments && text == other.text && starts.contentEquals(other.starts) &&
            ends.contentEquals(other.ends)

    override fun hashCode(): Int = text.hashCode()

    /** The chunks that show some of segment [ordinal]: one, or more when it runs across a chunk's cut. */
    fun chunksOf(ordinal: Int): IntRange {
        var first = -1
        var last = -1
        chunks.forEachIndexed { index, chunk ->
            if (chunk.indexOf(ordinal) >= 0) {
                if (first == -1) first = index
                last = index
            }
        }
        return if (first == -1) IntRange.EMPTY else first..last
    }
}

/**
 * The pieces of segments one chunk shows, ordered by segment: piece `i` shows segment [ordinals]`[i]` from display
 * offset [start] to [end] (exclusive) of the chunk's styled string ([StudyChunk.styled]). Its offsets differ when
 * quotations are spelled for the Hafs font, so both are kept; most chunks share one array for both.
 */
@Immutable
internal class ChunkSegments(
    val ordinals: IntArray,
    private val starts: IntArray,
    private val ends: IntArray,
    private val hafsStarts: IntArray = starts,
    private val hafsEnds: IntArray = ends,
) {
    val size: Int get() = ordinals.size

    fun start(
        index: Int,
        hafs: Boolean,
    ): Int = (if (hafs) hafsStarts else starts)[index]

    fun end(
        index: Int,
        hafs: Boolean,
    ): Int = (if (hafs) hafsEnds else ends)[index]

    /**
     * The piece of segment [ordinal], or -1 when this chunk shows none of it. Searched through a list view:
     * `IntArray.binarySearch` is the JVM's, not common Kotlin's.
     */
    fun indexOf(ordinal: Int): Int = ordinals.asList().binarySearch(ordinal).coerceAtLeast(-1)

    /** The piece shown at display [offset], or -1 when the offset falls between pieces (a space, a line break). */
    fun indexAt(
        offset: Int,
        hafs: Boolean,
    ): Int {
        val pieceStarts = if (hafs) hafsStarts else starts
        val pieceEnds = if (hafs) hafsEnds else ends
        var low = 0
        var high = size - 1
        while (low <= high) {
            val mid = (low + high) ushr 1
            when {
                offset < pieceStarts[mid] -> high = mid - 1
                offset >= pieceEnds[mid] -> low = mid + 1
                else -> return mid
            }
        }
        return -1
    }

    companion object {
        val None = ChunkSegments(IntArray(0), IntArray(0), IntArray(0))
    }
}

/**
 * The segments of [spans] (a parse of the whole running text) projected onto [chunks] (the same spans cut by
 * [chunkStudySpans]). Linear in the length of the text.
 */
internal fun segmentDocument(
    spans: List<StudySpan>,
    chunks: List<StudyChunk>,
): DocumentSegments =
    traceSection("tafsirSegments") {
        val text = canonicalText(spans)
        val ranges = studySegments(text)
        val starts = IntArray(ranges.size) { ranges[it].first }
        val ends = IntArray(ranges.size) { ranges[it].last + 1 }
        val keys = ranges.map { segmentKey(text.substring(it.first, it.last + 1)) }
        val projector = Projector(text, starts, ends)
        DocumentSegments(text, starts, ends, keys, chunks.map(projector::project))
    }

/** The canonical running text of [spans]: their text end to end, footnotes left out. */
internal fun canonicalText(spans: List<StudySpan>): String =
    buildString {
        for (span in spans) if (span.kind != StudySpanKind.FOOTNOTE) append(span.text)
    }

/** The [segmentKey] of each segment of [raw] study text: what finds a highlight again, without laying anything out. */
internal fun studySegmentKeys(raw: String): List<String> {
    val text = canonicalText(parseStudyText(raw))
    return studySegments(text).map { segmentKey(text.substring(it.first, it.last + 1)) }
}

/**
 * Walks the chunks in order over the canonical [text], so that every span of a chunk is found where it was cut from:
 * chunking only drops whitespace (the line break at a cut, the spaces after a sentence it cut after).
 */
private class Projector(
    private val text: String,
    private val starts: IntArray,
    private val ends: IntArray,
) {
    /** Where the next span is looked for in [text]. */
    private var cursor = 0

    /** The first segment that does not end before [cursor]: a segment can run on into the next chunk. */
    private var segment = 0

    /** Set when a span could not be found: the chunks after it show no segments rather than wrong ones. */
    private var lost = false

    fun project(chunk: StudyChunk): ChunkSegments {
        val runs = if (lost) null else runsOf(chunk).also { if (it == null) lost = true }
        val textRuns = runs?.filter { !it.footnote }.orEmpty()
        if (runs == null || textRuns.isEmpty()) return ChunkSegments.None
        val chunkStart = textRuns.first().start
        val chunkEnd = textRuns.last().end
        while (segment < starts.size && ends[segment] <= chunkStart) segment++
        val placed = place(runs, chunkEnd)
        // The cursor is past this chunk; segments ending in it are done with.
        while (segment < starts.size && ends[segment] <= chunkEnd) segment++
        return placed
    }

    /** Where [runs] show the segments from [segment] on that start before [chunkEnd]. */
    private fun place(
        runs: List<Run>,
        chunkEnd: Int,
    ): ChunkSegments {
        val ordinals = ArrayList<Int>()
        val plain = Pieces()
        val hafs = Pieces()
        var first = 0
        var s = segment
        while (s < starts.size && starts[s] < chunkEnd) {
            first = firstRun(runs, first, starts[s])
            if (first < runs.size && runs[first].start < ends[s]) {
                val last = lastRun(runs, first, ends[s])
                plain.add(runs[first], runs[last], starts[s], ends[s], hafs = false)
                hafs.add(runs[first], runs[last], starts[s], ends[s], hafs = true)
                ordinals += s
            }
            s++
        }
        val plainStarts = plain.starts()
        val plainEnds = plain.ends()
        val sameInHafs = runs.none { it.hafsLength != it.displayLength }
        return ChunkSegments(
            ordinals.toIntArray(),
            plainStarts,
            plainEnds,
            if (sameInHafs) plainStarts else hafs.starts(),
            if (sameInHafs) plainEnds else hafs.ends(),
        )
    }

    /**
     * The first run of text from [from] on that reaches past [segmentStart]: footnote markers before it belong to the
     * segment before.
     */
    private fun firstRun(
        runs: List<Run>,
        from: Int,
        segmentStart: Int,
    ): Int {
        var index = from
        while (index < runs.size && (runs[index].footnote || runs[index].end <= segmentStart)) index++
        return index
    }

    /**
     * The last run a segment ending at [segmentEnd] reaches from [first] on, footnote markers right after its end
     * included: a marker belongs to the segment before it.
     */
    private fun lastRun(
        runs: List<Run>,
        first: Int,
        segmentEnd: Int,
    ): Int {
        var last = first
        while (last + 1 < runs.size && runs[last + 1].reaches(segmentEnd)) last++
        return last
    }

    /** The runs of [chunk], each found in [text]; `null` when one is not where chunking would have left it. */
    private fun runsOf(chunk: StudyChunk): List<Run>? {
        val runs = ArrayList<Run>(chunk.spans.size)
        var display = 0
        var hafsDisplay = 0
        var footnote = chunk.firstFootnote
        for (span in chunk.spans) {
            if (span.kind == StudySpanKind.FOOTNOTE) {
                footnote++
                val length = footnoteMarkerLength(footnote)
                runs += Run(cursor, cursor, display, hafsDisplay, length, length, footnote = true)
                display += length
                hafsDisplay += length
                continue
            }
            val spanText = span.text
            while (!text.startsWith(spanText, cursor) && cursor < text.length && text[cursor].isWhitespace()) cursor++
            if (!text.startsWith(spanText, cursor)) return null
            val hafsLength = if (span.kind == StudySpanKind.QURAN) quotationLengthInHafs(spanText) else spanText.length
            runs += Run(cursor, cursor + spanText.length, display, hafsDisplay, spanText.length, hafsLength)
            cursor += spanText.length
            display += spanText.length
            hafsDisplay += hafsLength
        }
        return runs
    }
}

/**
 * A span of a chunk: canonical offsets [start] to [end], display offsets from [display] (from [hafsDisplay] when
 * quotations are spelled for the Hafs font). A footnote marker has no canonical text: it stands at [start].
 */
private class Run(
    val start: Int,
    val end: Int,
    val display: Int,
    val hafsDisplay: Int,
    val displayLength: Int,
    val hafsLength: Int,
    val footnote: Boolean = false,
) {
    fun displayEnd(hafs: Boolean): Int = if (hafs) hafsDisplay + hafsLength else display + displayLength

    /** Whether a segment ending at [segmentEnd] runs into this run: a footnote marker right at its end is its own. */
    fun reaches(segmentEnd: Int): Boolean = if (footnote) start <= segmentEnd else start < segmentEnd

    /**
     * The display offset of canonical [offset] in this run. Where the display spells the run with another length (a
     * quotation for Hafs), only its two ends map exactly; no segment ends inside a quotation, so the inside is
     * clamped.
     */
    fun map(
        offset: Int,
        hafs: Boolean,
    ): Int {
        val base = if (hafs) hafsDisplay else display
        val length = if (hafs) hafsLength else displayLength
        val into = offset - start
        return when {
            length == end - start -> base + into
            offset >= end -> base + length
            else -> base + into.coerceAtMost(length - 1)
        }
    }
}

private class Pieces {
    private val starts = ArrayList<Int>()
    private val ends = ArrayList<Int>()

    /** A segment from canonical [segmentStart] in [from] to [segmentEnd] in [to], in display offsets. */
    fun add(
        from: Run,
        to: Run,
        segmentStart: Int,
        segmentEnd: Int,
        hafs: Boolean,
    ) {
        startAt(from.map(maxOf(segmentStart, from.start), hafs))
        endAt(if (to.footnote) to.displayEnd(hafs) else to.map(minOf(segmentEnd, to.end), hafs))
    }

    private fun startAt(offset: Int) {
        starts += offset
    }

    private fun endAt(offset: Int) {
        ends += offset
    }

    fun starts() = starts.toIntArray()

    fun ends() = ends.toIntArray()
}

/** The length of the quotation [span] (with its brackets) once spelled for the Hafs font ([forHafs]). */
private fun quotationLengthInHafs(span: String): Int {
    // Only an end-of-ayah sign before digits is dropped; the other changes swap one character for one.
    if (NUMBERED_END_SIGN !in span) return span.length
    val words = span.removeSurrounding("$QURAN_OPEN", "$QURAN_CLOSE")
    return span.length - words.length + words.forHafs().length
}

private fun footnoteMarkerLength(number: Int): Int = number.toArabicIndicDigits().length + 2

private const val NUMBERED_END_SIGN = '۝'
private val WHITESPACE_RUN = Regex("""\s+""")
