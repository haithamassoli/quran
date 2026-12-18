package com.haithamassoli.aywabayan.ui.annotations

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import com.haithamassoli.aywabayan.core.study.segmentKey
import com.haithamassoli.aywabayan.data.annotations.AnnotationPassage
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotation
import com.haithamassoli.aywabayan.ui.study.studyDocument
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

internal class AnnotationMarksTest {
    private val entry = EntryKey(AyahKey(1, 2), "saadi")
    private val other = EntryKey(AyahKey(1, 3), "saadi")

    /** Segments 4-5 are one annotation, 9 another. */
    private val marks = EntryMarks(listOf(Placed(annotation("a", 4, 2), 4, 2), Placed(annotation("b", 9, 1), 9, 1)))

    @Test
    fun aTapSelectsASegmentOrTheWholeAnnotationItFallsIn() {
        assertEquals(AnnotationSelection(entry, 1, 1), tapSegment(null, entry, 1, marks))
        val annotated = tapSegment(null, entry, 5, marks)
        assertEquals(AnnotationSelection(entry, 4, 2, "a", AnnotationColor.Benefit), annotated)
        // A tap in the selection closes it.
        assertNull(tapSegment(annotated, entry, 4, marks))
    }

    @Test
    fun aSecondTapExtendsTheSelectionToTheRunBetween() {
        val one = AnnotationSelection(entry, 1, 1)
        assertEquals(AnnotationSelection(entry, 1, 3), tapSegment(one, entry, 3, marks))
        assertEquals(AnnotationSelection(entry, 0, 2), tapSegment(one, entry, 0, marks))
        // An annotation grows the same way, and stays itself.
        val annotated = Placed(annotation("a", 4, 2), 4, 2).selected(entry)
        assertEquals(annotated.copy(first = 4, count = 4), tapSegment(annotated, entry, 7, marks))
    }

    @Test
    fun aSelectionNeverRunsOverAnotherAnnotation() {
        // From 1 to 7 would cover «a»: «a» is selected instead.
        assertEquals("a", tapSegment(AnnotationSelection(entry, 1, 1), entry, 7, marks)?.id)
        // From 11 back to 6, «b» is in the way first.
        assertEquals("b", tapSegment(AnnotationSelection(entry, 11, 1), entry, 6, marks)?.id)
        // «a» grown to 9 would reach «b».
        val annotated = Placed(annotation("a", 4, 2), 4, 2).selected(entry)
        assertEquals("b", tapSegment(annotated, entry, 10, marks)?.id)
    }

    @Test
    fun aTapInAnotherEntryStartsAFreshSelection() {
        assertEquals(
            AnnotationSelection(other, 7, 1),
            tapSegment(AnnotationSelection(entry, 1, 1), other, 7, EntryMarks.None),
        )
    }

    @Test
    fun annotationsAreFoundByTheirTextAndNeverOverlap() {
        val keys = listOf("أ", "ب", "ج", "د", "ه").map(::segmentKey)
        val moved = annotation("moved", segment = 0, count = 1, quote = "ج")
        val gone = annotation("gone", segment = 1, count = 1, quote = "غائب")
        val older = annotation("older", segment = 2, count = 2, quote = "ج د", updated = 1)
        val newer = annotation("newer", segment = 3, count = 1, quote = "د", updated = 5)
        val found = resolveEntry(listOf(moved, gone, older, newer), keys)
        // «moved» is where its text is now; «gone» is not drawn; «older» overlaps «newer», which was changed last.
        assertEquals(listOf("moved" to 2, "newer" to 3), found.placed.map { it.id to it.first })
    }

    @Test
    fun aPassageOverAPieceThatIsNoSegmentIsFoundAgain() {
        // The line of asterisks between the two sentences is in the quote, but in no segment.
        val segments =
            requireNotNull(
                studyDocument("الحمد لله رب العالمين.\n* * *\nوهو الثناء على الله.", segmented = true).segments,
            )
        val passage = segments.passage(0, 2)
        assertEquals("الحمد لله رب العالمين. * * * وهو الثناء على الله.", passage.quote)
        val saved = annotation("a", 0, 2).copy(passage = passage)
        assertEquals(listOf(0), resolveEntry(listOf(saved), segments.keys).placed.map { it.first })
    }

    @Test
    fun aQuotationNamesItsTafsirAndAyahInArabicDigits() {
        assertEquals(
            "«﴿الحمد لله﴾ هو: الثناء على الله.» — تفسير السعدي [الفاتحة: ٢]",
            annotationQuoteText("﴿الحمد لله﴾ هو: الثناء على الله. ", "تفسير السعدي", AyahKey(1, 2)),
        )
    }

    private fun annotation(
        id: String,
        segment: Int,
        count: Int,
        quote: String = "نص",
        updated: Long = 0,
    ) = TafsirAnnotation(
        id = id,
        key = entry.ayah,
        page = 1,
        source = entry.source,
        passage = AnnotationPassage(segment, count, quote, segmentKey(quote), beforeKey = "", afterKey = ""),
        color = AnnotationColor.Benefit,
        note = null,
        createdAt = Instant.fromEpochMilliseconds(0),
        updatedAt = Instant.fromEpochMilliseconds(updated),
    )
}
