package com.haithamassoli.aywabayan.ui.study

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import com.haithamassoli.aywabayan.core.study.segmentKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class StudySegmentLayerTest {
    private fun styles(hafs: Boolean) =
        StudyTextStyles(
            SpanStyle(),
            SpanStyle(fontFamily = if (hafs) FontFamily.Serif else null),
            SpanStyle(),
            SpanStyle(),
            SpanStyle(),
        )

    /** What each chunk shows of each segment, in order: `ordinal to shown text`. */
    private fun shown(
        document: StudyDocument,
        hafs: Boolean,
    ): List<Pair<Int, String>> {
        val segments = requireNotNull(document.segments)
        return document.chunks.flatMapIndexed { index, chunk ->
            val text = chunk.styled(styles(hafs)).text
            val pieces = segments.chunks[index]
            (0 until pieces.size).map { i ->
                pieces.ordinals[i] to text.substring(pieces.start(i, hafs), pieces.end(i, hafs))
            }
        }
    }

    @Test
    fun aFootnoteMarkerShowsWithTheSegmentBeforeIt() {
        val document = studyDocument("قال ابن عباس كذا.¬في رواية أخرى.¥ ثم قال غيره كذا وكذا.", segmented = true)
        assertEquals(listOf(0 to "قال ابن عباس كذا.(١)", 1 to "ثم قال غيره كذا وكذا."), shown(document, hafs = false))
        // The marker is shown, never part of what the segment reads.
        assertEquals("قال ابن عباس كذا.", document.segments!!.quote(0, 1))
    }

    @Test
    fun aQuotationSpelledShorterForHafsMovesTheSegmentsAfterIt() {
        // المختصر 42:1: the end-of-ayah sign before the number is dropped for the Hafs font, which draws the number
        // in a medallion of its own.
        val raw = "افتتحت السورة بقوله: {حمٓ ۝١} وقد سبق الكلام على الحروف المقطعة. وهذا بيان آخر."
        val document = studyDocument(raw, segmented = true)
        val plain = shown(document, hafs = false)
        val hafs = shown(document, hafs = true)
        assertEquals(1 to "وهذا بيان آخر.", plain.last())
        assertEquals(1 to "وهذا بيان آخر.", hafs.last())
        assertEquals("افتتحت السورة بقوله: ﴿حمٓ ١﴾ وقد سبق الكلام على الحروف المقطعة.", hafs.first().second)
        assertEquals(plain.first().second.length - 1, hafs.first().second.length)
    }

    @Test
    fun aSegmentCutByAChunkShowsItsPartInEachChunk() {
        // The chunks cut a long paragraph after a dot and a space, an ellipsis's dot included; a segment does not
        // end there, so it runs on into the next chunk.
        val raw = "أول جملة في الفقرة تنتهي هنا. ثم يأتي كلام طويل ممتد... ويستمر بعدها حتى ينتهي. آخر جملة."
        val document = studyDocument(raw, chunkLength = 40, longParagraph = 40, segmented = true)
        assertEquals(2, document.chunks.size, "the paragraph is cut after the ellipsis")
        val segments = requireNotNull(document.segments)
        val pieces = shown(document, hafs = false)
        val split = pieces.groupBy({ it.first }, { it.second })
        assertTrue(split.values.any { it.size > 1 }, "a segment runs across a cut: $pieces")
        // Put back together, each segment's pieces read the segment.
        split.forEach { (ordinal, parts) ->
            assertEquals(segments.keys[ordinal], segmentKey(parts.joinToString(" ")))
        }
        assertEquals(segments.count, split.size)
    }

    @Test
    fun everySegmentOfATextWithHeadingsBlankLinesAndFootnotesIsShownWhole() {
        val raw =
            """
            *أسماؤها*

            قال الله تعالى: {الحمد لله رب العالمين} أي: الثناء على الله بصفاته.¬انظر التفسير.¥
            وقيل: _الحمد_ هو الشكر، والصحيح أن الحمد أعم من الشكر من وجه.¬ذكره ابن كثير.¥ وفيه نظر!
            """.trimIndent()
        for (chunkLength in listOf(30, 1_500)) {
            val document = studyDocument(raw, chunkLength = chunkLength, segmented = true)
            val segments = requireNotNull(document.segments)
            val split = shown(document, hafs = false).groupBy({ it.first }, { it.second })
            assertEquals((0 until segments.count).toList(), split.keys.sorted())
            split.forEach { (ordinal, parts) ->
                val read = parts.joinToString(" ").replace(MARKER, "")
                assertEquals(segments.keys[ordinal], segmentKey(read), "segment $ordinal at $chunkLength")
            }
        }
    }

    @Test
    fun aPieceIsFoundByAnOffsetInsideIt() {
        val pieces = ChunkSegments(intArrayOf(3, 4, 5), intArrayOf(0, 10, 20), intArrayOf(8, 18, 30))
        assertEquals(
            listOf(0, 0, -1, 1, 1, -1, 2, 2, -1),
            listOf(0, 7, 8, 10, 17, 19, 20, 29, 30).map {
                pieces.indexAt(it, false)
            },
        )
        assertEquals(1, pieces.indexOf(4))
        assertEquals(-1, pieces.indexOf(6))
    }

    private companion object {
        val MARKER = Regex("""\([٠-٩]+\)""")
    }
}
