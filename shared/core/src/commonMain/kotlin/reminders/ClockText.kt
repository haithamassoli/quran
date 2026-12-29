package com.haithamassoli.aywabayan.core.reminders

import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits
import kotlinx.datetime.LocalTime

private const val HALF_DAY_HOURS = 12

/** «٥:٠٧ ص», of twelve hours, with [am] or [pm] after it. */
fun LocalTime.clockText(
    am: String,
    pm: String,
    western: Boolean,
    showSeconds: Boolean = false,
): String {
    val hours = (hour % HALF_DAY_HOURS).let { if (it == 0) HALF_DAY_HOURS else it }
    val minutes = minute.toString().padStart(2, '0')
    val seconds = if (showSeconds) ":" + second.toString().padStart(2, '0') else ""
    return "$hours:$minutes$seconds ${if (hour < HALF_DAY_HOURS) am else pm}".inDigits(western)
}

/** This text with the digits 0-9 when [western], else with ٠-٩. */
fun String.inDigits(western: Boolean): String {
    if (!western) return withArabicIndicDigits()
    return buildString(length) {
        for (char in this@inDigits) append(if (char in '٠'..'٩') '0' + (char - '٠') else char)
    }
}
