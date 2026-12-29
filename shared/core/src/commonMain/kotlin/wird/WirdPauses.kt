package com.haithamassoli.aywabayan.core.wird

// The days without a portion.

internal fun WirdRecord.paused(
    today: Int,
    days: Int?,
): WirdRecord {
    val from = pauseOn(today)?.from ?: today
    return resumed(today).run {
        copy(
            pauses =
                pauses.filter { it.from != from } + WirdPause(from, days?.let { today + it }),
        )
    }
}

internal fun WirdRecord.resumed(today: Int): WirdRecord =
    copy(pauses = pauses.filter { it.from < today }.map { if (today in it) it.copy(until = today) else it })

/** Paused until the reader says so: there is no day to name for what comes after it. */
internal fun WirdRecord.stoppedOn(day: Int): Boolean = pauseOn(day)?.let { it.until == null } == true

fun WirdRecord.pauseOn(day: Int): WirdPause? = pauses.lastOrNull { day in it }
