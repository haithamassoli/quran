package com.haithamassoli.aywabayan.core.reminders

import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.wird.WirdRecord

// The planner reads nothing but the settings, so what the records say of the coming days is stored with them.

/** The settings with the days of the plan of «حفظي», and whether today's portion is done. */
fun ReminderSettings.knowing(record: HifzRecord): ReminderSettings {
    val reminds = record.portionReminds()
    return copy(portionDays = reminds.days, portionDoneDay = reminds.doneDay)
}

/** The settings with what the record of «وردي» says of [day] and those after it. */
fun ReminderSettings.knowing(
    record: WirdRecord,
    alerts: List<WirdAlert>,
    day: Int,
): ReminderSettings =
    copy(
        // Without the reminder nobody reads them, and saving plans every notification again.
        wirdDays = if (wird) alerts else emptyList(),
        quietUntil = record.quietUntil(day),
    )
