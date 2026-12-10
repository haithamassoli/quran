package com.haithamassoli.aywabayan.ui.bookmarks

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class BookmarkTimeTest {
    private val zone = TimeZone.of("Asia/Amman")
    private val now = at(2026, 12, 9, 18, 30)

    private fun at(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
    ): Instant = LocalDateTime(year, month, day, hour, minute).toInstant(zone)

    private fun format(placedAt: Instant) = formatPlacedAt(placedAt, now, zone, amLabel = "ص", pmLabel = "م")

    @Test
    fun todayShowsTheTimeOnATwelveHourClock() {
        assertEquals("٣:١٧ م", format(at(2026, 12, 9, 15, 17)))
        assertEquals("١٢:٠٥ ص", format(at(2026, 12, 9, 0, 5)))
        assertEquals("١٢:٠٠ م", format(at(2026, 12, 9, 12, 0)))
    }

    @Test
    fun anEarlierDayShowsTheDate() {
        assertEquals("١١‏/٩‏/٢٠٢٦", format(at(2026, 9, 11, 9, 0)))
        // Yesterday evening is not today, however close.
        assertEquals("٨‏/١٢‏/٢٠٢٦", format(at(2026, 12, 8, 23, 59)))
    }
}
