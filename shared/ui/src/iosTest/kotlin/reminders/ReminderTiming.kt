package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.core.reminders.ReminderEvent
import com.haithamassoli.aywabayan.core.reminders.ReminderSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlin.time.measureTime

/** Run with iosSimulatorArm64ReleaseTest. Measure planning only, excluding resource I/O and OS delivery. */
class ReminderTiming {
    @Test
    fun comparePlanningWindows() {
        val labels = testText("title")
        val settings =
            ReminderSettings(prayers = (0..4).toSet(), dailyCount = 32, afterPrayer = true, iqamaAlert = true)
        val planner = prayerPlanner(settings, labels)
        val start = Instant.parse("2026-12-14T07:00:00Z").toEpochMilliseconds()
        val expected = planner.events(start, 40).take(60)

        fun run(limit: Int): Long {
            val result: List<ReminderEvent>
            val elapsed = measureTime { result = planner.events(start, 40, limit).take(60) }
            assertEquals(expected, result)
            return elapsed.inWholeMicroseconds
        }
        repeat(3) {
            run(Int.MAX_VALUE)
            run(60)
        }
        val samples = List(11) { run(Int.MAX_VALUE) to run(60) }
        val full = samples.map { it.first }.sorted()
        val bounded = samples.map { it.second }.sorted()
        println("PERF reminders fullUs=$full boundedUs=$bounded")
    }
}
