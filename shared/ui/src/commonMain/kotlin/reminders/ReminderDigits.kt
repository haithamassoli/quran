package com.haithamassoli.aywabayan.ui.reminders

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.reminders.clockText
import com.haithamassoli.aywabayan.core.reminders.inDigits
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
fun String.displayDigits(western: Boolean = ReminderDigits.western): String = inDigits(western)

internal fun LocalTime.clockLabel(
    am: String,
    pm: String,
    showSeconds: Boolean = false,
    western: Boolean = ReminderDigits.western,
): String = clockText(am, pm, western, showSeconds)
