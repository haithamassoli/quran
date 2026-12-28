package com.haithamassoli.aywabayan.ui.index

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import com.haithamassoli.aywabayan.data.annotations.AnnotationPassage
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotation
import com.haithamassoli.aywabayan.data.saved.SavedAyah
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class NoteGroupsTest {
    private val amman = TimeZone.of("Asia/Amman")
    private val ayah = mark(AyahKey(18, 10), null, "2026-12-12T21:00:00Z")
    private val whole = mark(AyahKey(2, 186), "saadi", "2026-12-12T20:59:59Z")
    private val plain = passage(AyahKey(7, 1), "mokhtasar", null, "2026-12-12T12:00:00Z")
    private val review = passage(AyahKey(13, 28), "mokhtasar", AnnotationColor.Review, "2026-12-11T12:00:00Z")
    private val benefit = passage(AyahKey(2, 186), "saadi", AnnotationColor.Benefit, "2026-12-10T12:00:00Z")
    private val notes = listOf(ayah, whole, plain, review, benefit)

    private fun shown(view: NoteView) = noteGroups(notes, view, amman).flatMap { it.notes }

    @Test
    fun aPassageCountsAsItsTafsir() {
        assertEquals(listOf<SavedEntry>(ayah), shown(NoteView(NoteScope.AYAHS)))
        assertEquals(listOf(whole, plain, review, benefit), shown(NoteView(NoteScope.TAFSIRS)))
        assertEquals(listOf(whole, benefit), shown(NoteView(NoteScope.TAFSIRS, "saadi")))
    }

    @Test
    fun theNewestAreHeadedByTheirLocalDay() {
        val days = noteGroups(notes, NoteView(), amman).map { (it.heading as NoteHeading.Day).date to it.notes.size }
        val expected =
            listOf(13 to 1, 12 to 2, 11 to 1, 10 to 1).map { (day, count) ->
                LocalDate(2026, 12, day) to
                    count
            }
        assertEquals(expected, days)
    }

    @Test
    fun theMushafOrderKeepsTheNewestFirstWithinAnAyah() {
        assertEquals(listOf(whole, benefit, plain, review, ayah), shown(NoteView(order = NoteOrder.MUSHAF)))
    }

    @Test
    fun theColoursComeInTheirOwnOrderAndEveryOtherNoteAfterThem() {
        val groups = noteGroups(notes, NoteView(order = NoteOrder.COLOR), amman)
        val expected =
            listOf(
                NoteGroup(NoteHeading.Highlight(AnnotationColor.Benefit), listOf(benefit)),
                NoteGroup(NoteHeading.Highlight(AnnotationColor.Review), listOf(review)),
                NoteGroup(NoteHeading.Highlight(null), listOf(ayah, whole, plain)),
            )
        assertEquals(expected, groups)
    }

    @Test
    fun aChoiceTheNotesNoLongerOfferIsDropped() {
        val saadi = NoteView(NoteScope.TAFSIRS, "saadi", NoteOrder.COLOR)
        assertEquals(saadi, saadi.within(notes))
        assertEquals(NoteView(NoteScope.TAFSIRS), saadi.within(listOf(ayah, plain)))
        assertEquals(NoteView(), saadi.within(listOf(ayah)))
    }

    private fun mark(
        key: AyahKey,
        source: String?,
        at: String,
    ) = SavedEntry.Mark(SavedAyah(key, 1, Instant.parse(at), "note", source))

    private fun passage(
        key: AyahKey,
        source: String,
        color: AnnotationColor?,
        at: String,
    ) = SavedEntry.Passage(
        TafsirAnnotation(
            id = "$key$source$color",
            key = key,
            page = 1,
            source = source,
            passage = AnnotationPassage(0, 1, "quote", "quote", "", ""),
            color = color,
            note = "note",
            createdAt = Instant.parse(at),
            updatedAt = Instant.parse(at),
        ),
    )
}
