package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.ui.designsystem.clockLabel
import com.haithamassoli.aywabayan.ui.designsystem.displayDigits
import kotlinx.datetime.LocalTime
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
    fun clockPeriodsAndDigitsAreIndependentOfTheDeviceLocale() {
        assertEquals("12:00 ص", LocalTime(0, 0).clockLabel("ص", "م", western = true))
        assertEquals("١٢:٠٥ م", LocalTime(12, 5).clockLabel("ص", "م", western = false))
        assertEquals("1:09 م", LocalTime(13, 9).clockLabel("ص", "م", western = true))
        assertEquals("١١:٥٩:٠٧ م", LocalTime(23, 59, 7).clockLabel("ص", "م", true, false))
        assertEquals("2 من 33", "2 من ٣٣".displayDigits(western = true))
        assertEquals("٢ من ٣٣", "2 من ٣٣".displayDigits(western = false))
    }

    @Test
    fun theClockUsesCityTimeAndCountdownRoundsUpUntilTheBoundary() {
        val now = Instant.parse("2026-12-14T21:02:03Z").toEpochMilliseconds()
        val zone = TimeZone.of("Asia/Amman")
        val next = now + 3_622_001
        val labels = ReminderText(emptyList(), emptyList(), emptyList()) { "ص" }
        assertEquals("١٢:٠٢:٠٣ ص", widgetClock(now, next, zone, countdown = false, text = labels))
        assertEquals("٠١:٠٠:٢٣", widgetClock(now, next, zone, countdown = true, text = labels))
        assertEquals("٠٠:٠٠:٠١", widgetClock(next - 1, next, zone, countdown = true, text = labels))
        assertEquals("٠٠:٠٠:٠٠", widgetClock(next + 1, next, zone, countdown = true, text = labels))
    }
}
