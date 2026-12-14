package com.haithamassoli.aywabayan.data.settings

import kotlinx.serialization.Serializable

/** Calendar days in the device's local time zone. Only the latest checklist is retained. */
@Serializable
data class DailyPlan(
    val startPage: Int,
    val startDay: Int,
    val fresh: Int = 2,
    val near: Int = 5,
    val far: Int = 10,
    val checkedDay: Int = startDay,
    val checked: Set<Int> = emptySet(),
)
