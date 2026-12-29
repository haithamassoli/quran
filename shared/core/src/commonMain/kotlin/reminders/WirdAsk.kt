package com.haithamassoli.aywabayan.core.reminders

import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.core.wird.pauseOn
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.core.wird.wirdOn
import kotlinx.serialization.Serializable

// What the reminder asks of the record of «وردي». Apart from the settings and the planner: on the web the page of the
// wird loads this file, and should not load them with it.

/** What the reminder of one [part] of the wirds is about on [day], for a host to put into words ([WirdAlert]). */
@Serializable
data class WirdAsk(
    val day: Int,
    /** See [WirdStand.part]. */
    val part: String,
    /** A wird without an amount, of which nothing was read yet. */
    val open: Boolean,
    /** What is asked for, in order. None for an [open] wird, which asks for nothing. */
    val stands: List<WirdStand>,
)

/** What [local] and the [days] after it ask for, while they have not got it, each surah apart: it may have its own time. */
fun wirdAsks(
    record: WirdRecord,
    local: Int,
    days: Int,
): List<WirdAsk> {
    val today = record.today(local)
    return (local..local + days).flatMap { day ->
        // A day lived twice on a trip shows the later one's reading.
        val on = wirdOn(record, if (day == local) today else day, today)
        if (on.paused) return@flatMap emptyList()
        val pending = on.stands.filter { it.pending }.groupBy { it.part }
        val plans = on.stands.filter { it.surah == null }
        // An open wird asks for nothing, so it speaks only where no other of the plans does or did.
        val open =
            PLANS !in pending && plans.none { it.state == WirdState.DONE } &&
                plans.any { it.state == WirdState.OPEN && it.value == 0 }
        listOfNotNull(WirdAsk(day, PLANS, open = true, emptyList()).takeIf { open }) +
            pending.map { (part, stands) -> WirdAsk(day, part, open = false, stands) }
    }
}

/** The day before which nothing is reminded of, as the reader paused both portions on [day]; `null` without a pause. */
fun WirdRecord.quietUntil(day: Int): Int? = pauseOn(day)?.let { it.until ?: Int.MAX_VALUE }

/**
 * The part of the day one wird is: the number of a surah, or [PLANS] for each of the others, which share a reminder. A
 * notification carries the parts it is about to its answers, as a surah may have been reminded of apart.
 */
val WirdStand.part: String get() = surah?.toString() ?: PLANS

/** Several parts as one. */
internal fun joinedParts(parts: List<String>): String = parts.joinToString(BETWEEN)

/** Whether a notification about [part] asks for this wird; one about no part in particular asks for all. */
fun WirdStand.isIn(part: String): Boolean = part.isEmpty() || this.part in part.split(BETWEEN)

internal const val PLANS = "plans"
private const val BETWEEN = ","
