package com.haithamassoli.aywabayan.core.wird

import com.haithamassoli.aywabayan.core.util.ceilDiv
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
    /** The number of the surah, for a [WirdKind.SURAH]. */
    val surah: Int? = null,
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
    /**
     * The wirds there are on the day: the khatma first, then the reading and the tafsir, and last the surahs, of which
     * only those the day asks for. «الكهف» is no wird that rests from Saturday to Thursday. One still to read comes
     * before one that is done, as the first of all is where the reader goes on.
     */
    val stands: List<WirdStand>,
    /** What was read, by the app's count and by hand. */
    val read: WirdDay,
    val paused: Boolean = false,
    /** The day the portions come back, when the reader set one. */
    val until: Int? = null,
    /** Something was asked of the day and all of it is there. */
    val done: Boolean = stands.any { it.state == WirdState.DONE } && stands.none { it.pending },
) {
    /** The wird the ring in the reader shows, and the small widget: the first still to read, or the first there is. */
    val main: WirdStand? get() = stands.firstOrNull { it.pending } ?: stands.firstOrNull()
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
    val pause = record.pauseOn(day)
    val read = record.readOn(day)
    val stands = WirdKind.entries.map { record.stand(it, read, today) }.filter { it.state != WirdState.NONE }
    val surahs =
        record.surahs.keys
            .sorted()
            .map { record.stand(it, read, today) }
    val asked = surahs.filter { it.target > 0 }.sortedBy { it.state == WirdState.DONE }
    return WirdOn(day, stands + asked, read, pause != null, pause?.until)
}

/**
 * What the reader has yet to add on [day] for the mushaf's wirds to be done: the answer to «قرأت من مصحفي». The pages of
 * the khatma come first, as they take time too, and the tafsir is not read from a mushaf. `null` when nothing is left.
 * A paused day still has it: a notification from before the pause can be answered after it.
 *
 * @param asked the wirds the answer is about: a surah can have a reminder of its own.
 */
fun WirdRecord.toComplete(
    day: Int,
    asked: (WirdStand) -> Boolean = { true },
): WirdCommand.Add? {
    val stands =
        wirdOn(this, day, day).stands.filter {
            (it.pending || it.state == WirdState.PAUSED) && it.left > 0 &&
                asked(it)
        }
    val khatma = stands.find { it.kind == WirdKind.KHATMA }?.left ?: 0
    val reading = stands.find { it.kind == WirdKind.READING }
    val pages = if (reading?.pages == true) maxOf(khatma, reading.left) else khatma
    val seconds =
        if (reading == null || reading.pages) {
            0
        } else {
            reading.target * SECONDS_IN_MINUTE - readOn(day).run { readSeconds + pages * handPace(this) }
        }
    val minutes = ceilDiv(seconds.coerceAtLeast(0), SECONDS_IN_MINUTE)
    val surahs = stands.mapNotNull { it.surah }
    return WirdCommand.Add(day, pages, minutes, surahs = surahs).takeIf { it != WirdCommand.Add(day) }
}

/**
 * The day the record is on when the calendar says [local]. A reader who flies west lives a day twice; the second time
 * belongs to the later day, or the days would be out of order and its pages counted again.
 */
fun WirdRecord.today(local: Int): Int = days.lastOrNull()?.day?.takeIf { it - local in 1..DAYS_A_TRIP_REPEATS } ?: local

/** What was read on [day]; nothing for a day the record does not know. */
fun WirdRecord.readOn(day: Int): WirdDay =
    days.binarySearchBy(day) { it.day }.let { if (it >= 0) days[it] else WirdDay(day) }

internal fun WirdRecord.goals(kind: WirdKind): List<WirdGoal> =
    when (kind) {
        WirdKind.KHATMA -> khatmaDays
        WirdKind.READING -> reading
        WirdKind.TAFSIR -> tafsir
        WirdKind.SURAH -> emptyList()
    }

/** The goal of [kind] in force on [day]. */
fun WirdRecord.goalOn(
    kind: WirdKind,
    day: Int,
): WirdGoal? = goals(kind).inForce(day)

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
            pauseOn(day) != null -> WirdState.PAUSED
            target == 0 -> WirdState.REST
            else -> unfinished(value, day >= today || goals(kind).isFirst(goal, day))
        }
    return WirdStand(kind, state, pages, value, target)
}

internal fun unfinished(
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
internal fun List<WirdGoal>.isFirst(
    goal: WirdGoal,
    day: Int,
): Boolean = goal.from == day && inForce(day - 1) == null

private const val DAYS_A_TRIP_REPEATS = 1
