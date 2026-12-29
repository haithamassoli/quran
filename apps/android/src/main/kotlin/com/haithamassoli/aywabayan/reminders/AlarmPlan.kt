package com.haithamassoli.aywabayan.reminders

import com.haithamassoli.aywabayan.core.reminders.ReminderEvent
import java.util.concurrent.TimeUnit

private const val THROUGH_NEXT_FRIDAY = 8

internal data class AlarmPlan(
    val due: List<ReminderEvent> = emptyList(),
    val next: Long? = null,
)

/**
 * One alarm can represent several reminders. In Doze, Android may deliver it late enough to have missed
 * another event. Deliver only the newest group and never replay hours of obsolete alerts.
 */
internal fun planAlarm(
    now: Long,
    pending: Long?,
    events: (Long, Int) -> List<ReminderEvent>,
): AlarmPlan {
    // The planner excludes its starting instant. Include the event we set the alarm for.
    // A long idle period can cover several reminders. Even when the initial alarm is
    // obsolete, the last hour may contain a newer one worth delivering.
    val start =
        if (pending != null && pending in 1..now) {
            maxOf(pending, now - TimeUnit.HOURS.toMillis(1)) - 1
        } else {
            now
        }
    val daily = events(start, 2)
    // Only a Friday-only schedule usually needs more than today and tomorrow.
    val window = if (daily.any { it.atMillis > now }) daily else events(start, THROUGH_NEXT_FRIDAY)
    val latest = window.lastOrNull { it.atMillis <= now }?.atMillis
    return AlarmPlan(
        due = if (latest == null) emptyList() else window.filter { it.atMillis == latest },
        next = window.firstOrNull { it.atMillis > now }?.atMillis,
    )
}
