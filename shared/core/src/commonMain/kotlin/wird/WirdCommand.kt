package com.haithamassoli.aywabayan.core.wird

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Every change to a [WirdRecord]. The web app sends them as JSON, and so do the notifications' actions. */
@Serializable
sealed interface WirdCommand {
    /** What the app measured on [day] since the last time ([WirdClock]). */
    @Serializable
    @SerialName("read")
    data class Read(
        val day: Int,
        val seconds: Int = 0,
        val tafsir: Int = 0,
        val pages: List<Int> = emptyList(),
    ) : WirdCommand

    /** What the reader read elsewhere: pages of the mushaf, minutes of it, or minutes of tafsir. Less than 0 takes back. */
    @Serializable
    @SerialName("add")
    data class Add(
        val day: Int,
        val pages: Int = 0,
        val minutes: Int = 0,
        val tafsir: Int = 0,
    ) : WirdCommand

    /** What a widget counted on [day] in all: sent again, it changes nothing. */
    @Serializable
    @SerialName("widget")
    data class Widget(
        val day: Int,
        val taps: WirdTaps,
    ) : WirdCommand

    @Serializable
    @SerialName("goal")
    data class Goal(
        val kind: WirdKind,
        val unit: WirdUnit,
        val amounts: List<Int>,
    ) : WirdCommand

    /** Gives a wird up; what was read stays. */
    @Serializable
    @SerialName("end")
    data class End(
        val kind: WirdKind,
    ) : WirdCommand

    /** Starts a khatma, in place of the one there is. */
    @Serializable
    @SerialName("khatma")
    data class Khatma(
        val plan: WirdKhatmaPlan,
        val from: Int,
        /** The page the reader is at; those before it are read. */
        val at: Int = 1,
    ) : WirdCommand

    /** Another plan for the khatma there is, from today on. */
    @Serializable
    @SerialName("plan")
    data class Plan(
        val plan: WirdKhatmaPlan,
        /** The page the reader is at, when it is not where the app thinks. */
        val at: Int? = null,
        /** The day it begins on, for one that has not begun yet; `null` leaves the day it has. */
        val from: Int? = null,
    ) : WirdCommand

    /** No portions for [days] days, today among them, or until [Resume]. */
    @Serializable
    @SerialName("pause")
    data class Pause(
        val days: Int? = null,
    ) : WirdCommand

    @Serializable
    @SerialName("resume")
    data object Resume : WirdCommand
}

/** A khatma by the day [end], or of [rate] pages a day. */
@Serializable
data class WirdKhatmaPlan(
    val end: Int? = null,
    val rate: Int = PAGES_IN_JUZ,
    /** The days of the week it is read on, 0 for Sunday. */
    val weekdays: Set<Int> = (0 until DAYS_IN_WEEK).toSet(),
)

/** [command] applied on the day [local] of the device. Pure: the caller stores what it returns. */
fun WirdRecord.after(
    command: WirdCommand,
    local: Int,
): WirdRecord {
    val today = today(local)

    // What names an earlier day, as a notification answered after midnight does, means that day.
    fun on(day: Int) = if (day >= local) today else day
    return when (command) {
        is WirdCommand.Read -> read(command.copy(day = on(command.day)))
        is WirdCommand.Add -> add(command.copy(day = on(command.day)))
        is WirdCommand.Widget -> tapped(command.copy(day = on(command.day)))
        is WirdCommand.Goal -> withGoal(command.kind, WirdGoal(today, command.unit, command.amounts))
        is WirdCommand.End -> ended(command.kind, today)
        is WirdCommand.Khatma -> begun(command, today)
        is WirdCommand.Plan -> planned(command, today)
        is WirdCommand.Pause -> paused(today, command.days)
        is WirdCommand.Resume -> resumed(today)
    }.run { days.lastOrNull()?.takeIf { it.day == today }?.let(::with) ?: this }
}

/**
 * What the reader has yet to add on [day] for the mushaf's wirds to be done: the answer to «قرأت من مصحفي». The pages of
 * the khatma come first, as they take time too, and the tafsir is not read from a mushaf. `null` when nothing is left.
 */
fun WirdRecord.toComplete(day: Int): WirdCommand.Add? {
    val stands = wirdOn(this, day, day).stands.filter { it.pending }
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
    return WirdCommand.Add(day, pages, minutes).takeIf { pages > 0 || minutes > 0 }
}

/** What undoes [this]. */
fun WirdCommand.Add.undone(): WirdCommand.Add = copy(pages = -pages, minutes = -minutes, tafsir = -tafsir)

private fun WirdRecord.read(command: WirdCommand.Read): WirdRecord {
    val day = command.day
    val latest = isLatest(day)
    val now = if (latest) nowOn(day) else WirdNow()
    val told = command.pages.filterTo(mutableSetOf()) { it in 1..MUSHAF_PAGES }
    val pages = told - now.seen
    // A page marked by hand and then read in the app is one page, and its time is the time it took.
    val read = readOn(day)
    val byHand = pages.filter { it in read.hand }
    // A page read again too: the khatma may have begun, or been set back, since. Nothing new to tell changes nothing.
    val offered = if (told.isEmpty()) told else now.ahead + told
    val (khatma, fresh) = khatma.reading(offered, day)
    val ahead = (now.ahead + told) - khatma?.read.orEmpty()
    val next =
        read.copy(
            seconds = read.seconds + command.seconds.coerceAtLeast(0),
            tafsir = read.tafsir + command.tafsir.coerceAtLeast(0),
            pages = read.pages + pages.size,
            handPages = (read.handPages - byHand.size).coerceAtLeast(0),
            hand = read.hand - told,
            khatma = read.khatma + fresh,
        )
    return copy(
        khatma = khatma?.closed(lastOfKhatma(day)),
        now = if (latest) WirdNow(now.seen + told, ahead) else this.now,
        // Whichever day they were marked by hand on, undoing that no longer takes them back.
        days = days.map { if (it.hand.none(told::contains)) it else it.copy(hand = it.hand - told) },
    ).with(next)
}

private fun WirdRecord.add(command: WirdCommand.Add): WirdRecord {
    val day = command.day
    val now = if (isLatest(day)) nowOn(day) else now
    val read = readOn(day)
    val pages = command.pages.coerceAtLeast(-read.handPages)
    val open = khatma?.takeIf { day >= it.from }
    val marked = open?.run { (first..last).filter { it !in this.read }.take(pages.coerceAtLeast(0)) }.orEmpty()
    // The last ones marked are the first to go. What was read in the app since is not among them.
    val unmarked = read.hand.sortedDescending().take((-pages).coerceAtLeast(0))
    val next =
        read.copy(
            handPages = read.handPages + pages,
            handMinutes = (read.handMinutes + command.minutes).coerceIn(0, MINUTES_IN_DAY),
            handTafsir = (read.handTafsir + command.tafsir).coerceIn(0, MINUTES_IN_DAY),
            pace = handPace(read),
            hand = read.hand + (marked - now.seen) - unmarked.toSet(),
            khatma = (read.khatma + marked.size - unmarked.size).coerceAtLeast(0),
        )
    return copy(
        khatma = open?.run { copy(read = this.read + marked - unmarked.toSet()).closed(lastOfKhatma(day)) } ?: khatma,
        now = now,
    ).with(next)
}

private fun WirdRecord.tapped(command: WirdCommand.Widget): WirdRecord {
    val before = readOn(command.day).taps
    val more =
        WirdCommand.Add(
            command.day,
            (command.taps.pages - before.pages).coerceAtLeast(0),
            (command.taps.minutes - before.minutes).coerceAtLeast(0),
            (command.taps.tafsir - before.tafsir).coerceAtLeast(0),
        )
    if (more == WirdCommand.Add(command.day)) return this
    return add(more).run { with(readOn(command.day).copy(taps = command.taps)) }
}

/** The pace a day's pages by hand are counted at: the reader's own, and the same all day so that undoing is exact. */
private fun WirdRecord.handPace(read: WirdDay) = if (read.handPages > 0 && read.pace > 0) read.pace else pace(read.day)

/** [day], or a later one the khatma was read on: pages added to an earlier day do not finish it before that. */
private fun WirdRecord.lastOfKhatma(day: Int) = maxOf(day, days.lastOrNull { it.khatma > 0 }?.day ?: day)

private fun WirdRecord.isLatest(day: Int) = days.lastOrNull()?.let { it.day <= day } != false

private fun WirdRecord.nowOn(day: Int) = if (days.lastOrNull()?.day == day) now else WirdNow()

/** The record with [day], and with what the khatma asked of it, which later days can no longer tell. */
private fun WirdRecord.with(day: WirdDay): WirdRecord {
    val stands = khatma != null && day.day >= khatma.from && (isLatest(day.day) || day.asked == 0)
    val asked =
        when {
            !khatmaDays.asks(day.day) -> 0
            stands -> khatma.portion(day, khatmaDays)
            else -> day.asked
        }
    val at = days.binarySearchBy(day.day) { it.day }
    val next = day.copy(asked = asked)
    return copy(
        days =
            if (at >= 0) {
                days.toMutableList().apply { this[at] = next }
            } else {
                days.toMutableList().apply { add(-at - 1, next) }
            },
    )
}

private const val MINUTES_IN_DAY = 24 * 60
