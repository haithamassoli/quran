package io.github.haithamassoli44.quran.ui.bookmarks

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

    private fun format(
        placedAt: Instant,
        arabic: Boolean,
    ) = formatPlacedAt(
        placedAt,
        now,
        zone,
        arabic,
        amLabel = if (arabic) "ص" else "AM",
        pmLabel = if (arabic) "م" else "PM",
    )

    @Test
    fun todayShowsTheTimeOnATwelveHourClock() {
        assertEquals("٣:١٧ م", format(at(2026, 12, 9, 15, 17), arabic = true))
        assertEquals("3:17 PM", format(at(2026, 12, 9, 15, 17), arabic = false))
        assertEquals("١٢:٠٥ ص", format(at(2026, 12, 9, 0, 5), arabic = true))
        assertEquals("12:00 PM", format(at(2026, 12, 9, 12, 0), arabic = false))
    }

    @Test
    fun anEarlierDayShowsTheDate() {
        assertEquals("١١‏/٩‏/٢٠٢٦", format(at(2026, 9, 11, 9, 0), arabic = true))
        assertEquals("9/11/2026", format(at(2026, 9, 11, 9, 0), arabic = false))
        // Yesterday evening is not today, however close.
        assertEquals("12/8/2026", format(at(2026, 12, 8, 23, 59), arabic = false))
    }
}
