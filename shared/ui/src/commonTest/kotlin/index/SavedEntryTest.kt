package com.haithamassoli.aywabayan.ui.index

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.annotations.AnnotationPassage
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotation
import com.haithamassoli.aywabayan.data.saved.SavedAyah
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class SavedEntryTest {
    private val amman = TimeZone.of("Asia/Amman")
    private val first = SavedEntry.Mark(SavedAyah(AyahKey(1, 1), 1, Instant.parse("2026-12-12T20:59:59Z"), null))
    private val next = SavedEntry.Mark(SavedAyah(AyahKey(2, 1), 2, Instant.parse("2026-12-12T21:00:00Z"), null))
    private val last =
        SavedEntry.Mark(next.saved.copy(key = AyahKey(2, 2), updatedAt = Instant.parse("2026-12-12T21:01:00Z")))
    private val entries = listOf(last, next, first)

    @Test
    fun localMidnightSeparatesDaysAndKeepsNewestFirst() {
        val days = savedGroups(entries, false, amman)
        assertEquals(listOf(listOf(last, next), listOf(first)), days.values.toList())
        assertEquals(1, savedGroups(entries, false, TimeZone.UTC).size)
    }

    @Test
    fun pagesAreInMushafOrderIncludingWithinAPage() {
        val pages = savedGroups(entries, true, amman)
        assertEquals(listOf(1, 2), pages.keys.toList())
        assertEquals(listOf(next, last), pages[2])
    }

    @Test
    fun theNotesHoldThoseOnPassagesAmongTheOthersAndNoBareHighlight() {
        fun passage(
            id: String,
            at: String,
            note: String?,
        ) = TafsirAnnotation(
            id = id,
            key = AyahKey(2, 1),
            page = 2,
            source = "book",
            passage = AnnotationPassage(0, 1, "quote", "quote", "", ""),
            color = null,
            note = note,
            createdAt = Instant.parse(at),
            updatedAt = Instant.parse(at),
        )
        val between = passage("a", "2026-12-12T21:00:30Z", "note")
        val also = passage("b", "2026-12-12T20:00:00Z", "note")
        val bare = passage("c", "2026-12-12T22:00:00Z", null)
        val notes = allNotes(entries.map { it.saved }, listOf(bare, between, also))
        val expected = listOf(last, SavedEntry.Passage(between), next, first, SavedEntry.Passage(also))
        assertEquals(expected, notes)
        // Two notes on one tafsir of one ayah are two rows: a list with one key twice crashes.
        assertEquals(notes.size, notes.map { it.rowKey }.toSet().size)
    }
}
