package com.haithamassoli.aywabayan.ui.reminders

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits
import kotlinx.datetime.LocalTime

/** Native hosts restore this before composing or updating widgets, including on a cold launch. */
object ReminderDigits {
    var western by mutableStateOf(false)
        private set
    private var persist: (Boolean) -> Unit = {}

    fun attach(
        useWestern: Boolean,
        save: (Boolean) -> Unit,
    ) {
        western = useWestern
        persist = save
    }

    internal fun select(useWestern: Boolean) {
        if (western == useWestern) return
        western = useWestern
        persist(useWestern)
    }
}

fun Int.displayNumber(): String = toString().displayDigits()

/** Format labels only in prayer and remembrance, including their home-screen widgets. */
fun String.displayDigits(western: Boolean = ReminderDigits.western): String {
    if (!western) return withArabicIndicDigits()
    return buildString(length) {
        for (char in this@displayDigits) append(if (char in '٠'..'٩') '0' + (char - '٠') else char)
    }
}

private const val HALF_DAY_HOURS = 12

internal fun LocalTime.clockLabel(
    am: String,
    pm: String,
    showSeconds: Boolean = false,
    western: Boolean = ReminderDigits.western,
): String {
    val hours = (hour % HALF_DAY_HOURS).let { if (it == 0) HALF_DAY_HOURS else it }
    val minutes = minute.toString().padStart(2, '0')
    val seconds = if (showSeconds) ":" + second.toString().padStart(2, '0') else ""
    return "$hours:$minutes$seconds ${if (hour < HALF_DAY_HOURS) am else pm}".displayDigits(western)
}
