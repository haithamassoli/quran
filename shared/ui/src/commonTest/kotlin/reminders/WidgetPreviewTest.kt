package com.haithamassoli.aywabayan.ui.reminders

import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class WidgetPreviewTest {
    @Test
    fun bothButtonsKeepTheCompletedRoundUntilTheNextTap() {
        var saved = 32
        lateinit var counter: TasbihCounter
        counter = TasbihCounter { counter.update(++saved) }
        assertEquals(0, counter.progress.count)
        assertEquals(1, counter.progress.round)
        counter.update(saved)
        counter.increment()
        assertEquals(33, counter.progress.count)
        assertEquals(1, counter.progress.round)
        assertEquals(1f, counter.progress.fraction)
        counter.update(++saved)
        assertEquals(1, counter.progress.count)
        assertEquals(2, counter.progress.round)
        repeat(32) { counter.increment() }
        assertEquals(33, counter.progress.count)
        assertEquals(2, counter.progress.round)
    }

    @Test
    fun theClockUsesCityTimeAndCountdownRoundsUpUntilTheBoundary() {
        val now = Instant.parse("2026-12-14T21:02:03Z").toEpochMilliseconds()
        val zone = TimeZone.of("Asia/Amman")
        val next = now + 3_622_001
        assertEquals("٠٠:٠٢:٠٣", widgetClock(now, next, zone, countdown = false))
        assertEquals("٠١:٠٠:٢٣", widgetClock(now, next, zone, countdown = true))
        assertEquals("٠٠:٠٠:٠١", widgetClock(next - 1, next, zone, countdown = true))
        assertEquals("٠٠:٠٠:٠٠", widgetClock(next + 1, next, zone, countdown = true))
    }
}
