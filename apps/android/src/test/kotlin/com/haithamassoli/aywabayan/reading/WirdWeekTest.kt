package com.haithamassoli.aywabayan.reading

import com.haithamassoli.aywabayan.ui.wird.WirdCardDay
import com.haithamassoli.aywabayan.ui.wird.WirdCardRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The widget turns at midnight from what was delivered days before, with no app to ask. */
class WirdWeekTest {
    /** As WirdWords delivers them: from the Saturday of the week of the delivery, weeks ahead. */
    private val delivered = (SATURDAY..SATURDAY + 40).map { day(it, "due") }

    @Test
    fun theWidgetTakesTodayAndItsWeekByTheDate() {
        val wednesday = delivered.weekOf(SATURDAY + 4)!!
        assertEquals(SATURDAY + 4, wednesday.today.day)
        assertEquals((SATURDAY..SATURDAY + 6).toList(), wednesday.days.map { it?.day })

        // Past Friday the week starts again on the Saturday after, which the delivery already holds.
        val next = delivered.weekOf(SATURDAY + 7)!!
        assertEquals((SATURDAY + 7..SATURDAY + 13).toList(), next.days.map { it?.day })
    }

    @Test
    fun aDeliveryTooOldForTodayAsksToOpenTheApp() {
        assertNull(delivered.weekOf(SATURDAY + 41))
        assertNull(delivered.weekOf(SATURDAY - 1))
    }

    @Test
    fun eachDayIsMarkedByWhatItAsksAndWhatWasRead() {
        assertEquals(DayMark.DONE, day(0, "done", share = 1.0).mark)
        assertEquals(DayMark.PART, day(0, "part", share = 0.3).mark)
        // A day delivered as today's and passed since is still «due»: what was read still shows.
        assertEquals(DayMark.PART, day(0, "due", share = 0.3).mark)
        assertEquals(DayMark.EMPTY, day(0, "missed").mark)
        assertEquals(DayMark.DONE, day(0, "open", share = 1.0, rows = listOf(wird("reading", "open", value = 3))).mark)
        assertEquals(DayMark.EMPTY, day(0, "open", rows = listOf(wird("reading", "open"))).mark)
        // A past day of an open wird has no rows: it was read or not, and is never called missed.
        assertEquals(DayMark.DONE, day(0, "open", share = 1.0).mark)
        assertEquals(DayMark.REST, day(0, "open").mark)
        for (state in listOf("rest", "paused", "none")) assertEquals(DayMark.REST, day(0, state).mark)
    }

    private fun day(
        day: Int,
        state: String,
        share: Double = 0.0,
        rows: List<WirdCardRow> = emptyList(),
    ) = WirdCardDay(day, state, done = 0, asked = 1, share, finished = "", note = "", rows)

    private companion object {
        /** 2026-12-19. */
        const val SATURDAY = 20_806
    }
}
