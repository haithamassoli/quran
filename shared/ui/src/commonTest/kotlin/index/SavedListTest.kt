package com.haithamassoli.aywabayan.ui.index

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.saved.SavedAyah
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class SavedListTest {
    private val amman = TimeZone.of("Asia/Amman")
    private val first = SavedAyah(AyahKey(1, 1), 1, Instant.parse("2026-12-12T20:59:59Z"), null)
    private val next = SavedAyah(AyahKey(2, 1), 2, Instant.parse("2026-12-12T21:00:00Z"), null)
    private val last = next.copy(key = AyahKey(2, 2), updatedAt = Instant.parse("2026-12-12T21:01:00Z"))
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
}
