package com.haithamassoli.aywabayan.core.reminders

import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import kotlinx.serialization.Serializable

// Apart from the settings and the planner, as `WirdAsk.kt` is.

/** What the reminder of «حفظي» needs of the record: the weekdays the plan has, and the day whose portion is done. */
@Serializable
data class PortionReminds(
    /** Counted from Sunday, 0 to 6. None before the plan began and while it is paused. */
    val days: Set<Int>,
    val doneDay: Int?,
)

fun HifzRecord.portionReminds(): PortionReminds {
    val day = day?.takeIf { portion -> portion.items.isNotEmpty() && portion.items.all { it.done } }
    return PortionReminds(if (started && !plan.paused) plan.weekdays.toSet() else emptySet(), day?.day)
}
