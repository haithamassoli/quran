package com.haithamassoli.aywabayan.core.wird

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How one wird stands on one day. */
@Serializable
enum class WirdState {
    /** There was no such wird on that day. */
    @SerialName("none")
    NONE,

    /** An open wird: counted, never judged. */
    @SerialName("open")
    OPEN,

    @SerialName("rest")
    REST,

    @SerialName("paused")
    PAUSED,

    @SerialName("done")
    DONE,

    /** Today or a day to come, with something left; also the day a wird began on, which was not a whole one. */
    @SerialName("due")
    DUE,

    @SerialName("part")
    PART,

    @SerialName("missed")
    MISSED,
}

@Serializable
data class WirdStand(
    val kind: WirdKind,
    val state: WirdState,
    /** What [value] and [target] count: minutes or pages. */
    val pages: Boolean = false,
    val value: Int = 0,
    val target: Int = 0,
) {
    val left: Int get() = (target - value).coerceAtLeast(0)

    /** Whether the day is one of those the reader's commitment is worked out of. */
    val judged: Boolean get() = state == WirdState.DONE || state == WirdState.PART || state == WirdState.MISSED

    /** Something is asked for and is not there yet. */
    val pending: Boolean get() = state == WirdState.DUE && target > 0
}

/** Everything about one [day]. */
@Serializable
data class WirdOn(
    val day: Int,
    /** The wirds there are on the day, the khatma first and the tafsir last. */
    val stands: List<WirdStand>,
    /** What was read, by the app's count and by hand. */
    val read: WirdDay,
    val paused: Boolean = false,
    /** The day the portions come back, when the reader set one. */
    val until: Int? = null,
    /** Something was asked of the day and all of it is there. */
    val done: Boolean = stands.any { it.state == WirdState.DONE } && stands.none { it.pending },
) {
    /** The wird the widget, the ring in the reader and the head of the screen show. */
    val main: WirdStand? get() = stands.firstOrNull()
}

/**
 * [day] as it stands [today]. For a day to come, as if nothing were read until then: the reminder and the widgets plan
 * weeks ahead with it.
 */
fun wirdOn(
    record: WirdRecord,
    day: Int,
    today: Int,
): WirdOn {
    val pause = record.pauses.lastOrNull { day in it }
    val read = record.readOn(day)
    val stands = WirdKind.entries.map { record.stand(it, read, today) }.filter { it.state != WirdState.NONE }
    return WirdOn(day, stands, read, pause != null, pause?.until)
}

/**
 * The day the record is on when the calendar says [local]. A reader who flies west lives a day twice; the second time
 * belongs to the later day, or the days would be out of order and its pages counted again.
 */
fun WirdRecord.today(local: Int): Int = days.lastOrNull()?.day?.takeIf { it - local in 1..DAYS_A_TRIP_REPEATS } ?: local

internal fun WirdRecord.readOn(day: Int): WirdDay =
    days.binarySearchBy(day) { it.day }.let { if (it >= 0) days[it] else WirdDay(day) }

internal fun WirdRecord.goals(kind: WirdKind): List<WirdGoal> =
    when (kind) {
        WirdKind.KHATMA -> khatmaDays
        WirdKind.READING -> reading
        WirdKind.TAFSIR -> tafsir
    }

/** The goal of [kind] in force on [day]. */
fun WirdRecord.goalOn(
    kind: WirdKind,
    day: Int,
): WirdGoal? = goals(kind).lastOrNull { it.from <= day }?.takeUnless { it.ended }

internal fun WirdRecord.stand(
    kind: WirdKind,
    read: WirdDay,
    today: Int,
): WirdStand {
    val day = read.day
    val goal = goalOn(kind, day)?.takeUnless { kind == WirdKind.KHATMA && isAfterKhatma(day) }
    val pages = kind == WirdKind.KHATMA || goal?.unit == WirdUnit.PAGES
    val value = valueOf(kind, read, pages)
    val amount = goal?.takeIf { it.unit != WirdUnit.OPEN }?.on(day) ?: 0
    val target = if (kind == WirdKind.KHATMA && amount > 0) askedOn(read, today) else amount
    val state =
        when {
            goal == null -> WirdState.NONE
            goal.unit == WirdUnit.OPEN -> WirdState.OPEN
            target in 1..value -> WirdState.DONE
            pauses.any { day in it } -> WirdState.PAUSED
            target == 0 -> WirdState.REST
            else -> unfinished(value, day >= today || isFirst(kind, goal, day))
        }
    return WirdStand(kind, state, pages, value, target)
}

private fun unfinished(
    value: Int,
    open: Boolean,
): WirdState =
    when {
        open -> WirdState.DUE
        value > 0 -> WirdState.PART
        else -> WirdState.MISSED
    }

internal fun valueOf(
    kind: WirdKind,
    read: WirdDay,
    pages: Boolean,
): Int =
    when {
        kind == WirdKind.KHATMA -> read.khatma
        kind == WirdKind.TAFSIR -> read.tafsirSeconds / SECONDS_IN_MINUTE
        pages -> read.allPages
        else -> read.readSeconds / SECONDS_IN_MINUTE
    }

private fun WirdRecord.isAfterKhatma(day: Int) = khatma?.finished?.let { day > it && khatma.from <= day } == true

/** Whether the wird began on [day], and not only its amounts. */
private fun WirdRecord.isFirst(
    kind: WirdKind,
    goal: WirdGoal,
    day: Int,
): Boolean = goal.from == day && goals(kind).lastOrNull { it.from < day }?.ended != false

/** What the khatma asked of a day of reading: kept with the day, and for one that was missed as on the day before it. */
private fun WirdRecord.askedOn(
    read: WirdDay,
    today: Int,
): Int =
    if (khatma == null || read.day < maxOf(today, khatma.from)) {
        read.asked.takeIf { it > 0 }
            ?: days.lastOrNull { it.day < read.day && it.asked > 0 }?.asked
            ?: khatma?.rate
            ?: 1
    } else {
        khatma.portion(read, khatmaDays)
    }

private const val DAYS_A_TRIP_REPEATS = 1
