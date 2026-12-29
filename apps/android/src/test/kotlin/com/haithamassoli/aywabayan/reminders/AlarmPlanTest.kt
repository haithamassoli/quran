package com.haithamassoli.aywabayan.reminders

import com.haithamassoli.aywabayan.core.reminders.ReminderEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AlarmPlanTest {
    private fun event(
        at: Long,
        title: String = "",
    ) = ReminderEvent(at, title, "", "")

    @Test
    fun aDelayedAlarmCoalescesMissedInstantsAndPreservesSimultaneousAlerts() {
        val simultaneous = listOf(event(20, "prayer"), event(20, "dhikr"))
        val plan =
            planAlarm(now = 25, pending = 10) { from, days ->
                assertEquals(9L, from)
                assertEquals(2, days)
                listOf(event(10)) + simultaneous + event(30)
            }
        assertEquals(simultaneous, plan.due)
        assertEquals(30L, plan.next)
    }

    @Test
    fun aFridayOnlyScheduleContinuesAfterThisFriday() {
        val plan =
            planAlarm(now = 10, pending = 10) { _, days ->
                if (days == 2) listOf(event(10)) else listOf(event(10), event(100))
            }
        assertEquals(listOf(event(10)), plan.due)
        assertEquals(100L, plan.next)
    }

    @Test
    fun aRebuildOnlySchedulesFutureEvents() {
        val now = 7_200_000L
        listOf(null, 0L, now + 1).forEach { pending ->
            val plan =
                planAlarm(now, pending) { start, _ ->
                    assertEquals(now, start)
                    listOf(event(now + 1))
                }
            assertTrue(plan.due.isEmpty())
            assertEquals(now + 1, plan.next)
        }
    }

    @Test
    fun aLongIdlePeriodCanStillHaveARecentReminder() {
        val now = 7_200_000L
        val recent = event(now - 60_000L)
        val plan =
            planAlarm(now, pending = 1L) { start, _ ->
                assertEquals(3_599_999L, start)
                listOf(recent, event(now + 1))
            }
        assertEquals(listOf(recent), plan.due)
        assertEquals(now + 1, plan.next)
    }
}
