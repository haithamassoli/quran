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
        /** Surahs marked as read; the negative of one takes its mark back. */
        val surahs: List<Int> = emptyList(),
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
        /** Of the mushaf from the page [first] to [last]: a juz or a surah alone is one too. */
        val first: Int = 1,
        val last: Int = MUSHAF_PAGES,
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

    /** [surah] on these days of the week, 0 for Sunday; on none of them, it is given up. */
    @Serializable
    @SerialName("surah")
    data class Surah(
        val surah: Int,
        val weekdays: Set<Int>,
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

/** A khatma by the day [end], of [rate] pages a day, or of so many [quarters] of a hizb. */
@Serializable
data class WirdKhatmaPlan(
    val end: Int? = null,
    val rate: Int = PAGES_IN_JUZ,
    /** The days of the week it is read on, 0 for Sunday. */
    val weekdays: Set<Int> = (0 until DAYS_IN_WEEK).toSet(),
    /** Quarters of a hizb a day, in place of [rate]: 8 are a juz. A day then ends where one of them does. */
    val quarters: Int? = null,
)

/** [command] applied on the day [local] of the device. Pure: the caller stores what it returns. */
fun WirdRecord.after(
    command: WirdCommand,
    local: Int,
): WirdRecord {
    val today = today(local)

    val on = { day: Int -> dayMeant(day, local, today) }
    return when (command) {
        is WirdCommand.Read -> read(command.copy(day = on(command.day)))
        is WirdCommand.Add -> add(command.copy(day = on(command.day)))
        is WirdCommand.Widget -> tapped(command.copy(day = on(command.day)))
        is WirdCommand.Goal -> withGoal(command.kind, WirdGoal(today, command.unit, command.amounts))
        is WirdCommand.End -> ended(command.kind, today)
        is WirdCommand.Khatma -> begun(command, today)
        is WirdCommand.Plan -> planned(command, today)
        is WirdCommand.Surah -> withSurah(command, today)
        is WirdCommand.Pause -> paused(today, command.days)
        is WirdCommand.Resume -> resumed(today)
    }.run { days.lastOrNull()?.takeIf { it.day == today }?.let(::with) ?: this }
}

/** What names an earlier day than [local], as a notification answered after midnight does, means that day. */
private fun dayMeant(
    day: Int,
    local: Int,
    today: Int,
) = if (day >= local) today else day

/** What undoes [this]. */
fun WirdCommand.Add.undone(): WirdCommand.Add =
    copy(pages = -pages, minutes = -minutes, tafsir = -tafsir, surahs = surahs.map { -it })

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
    val khatma = khatma.reading(offered, day)
    // One of them can be of the day already, when the sync brought the day and the khatma is still to come.
    val new = khatma?.read.orEmpty() - this.khatma?.read.orEmpty() - now.khatma
    val ahead = (now.ahead + told) - khatma?.read.orEmpty()
    val next =
        read.copy(
            seconds = read.seconds + command.seconds.coerceAtLeast(0),
            tafsir = read.tafsir + command.tafsir.coerceAtLeast(0),
            pages = read.pages + pages.size,
            handPages = (read.handPages - byHand.size).coerceAtLeast(0),
            hand = read.hand - told,
            khatma = read.khatma + new.size,
            surahs = read.surahs + surahsWhole(now.seen + told, told),
        )
    return copy(
        khatma = khatma?.closed(lastOfKhatma(day)),
        now = if (latest) WirdNow(now.seen + told, ahead, now.khatma + new) else this.now,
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
            handSurahs =
                read.handSurahs + command.surahs.filter { it in 1..SURAHS } - command.surahs.map { -it }.toSet(),
        )
    return copy(
        khatma = open?.run { copy(read = this.read + marked - unmarked.toSet()).closed(lastOfKhatma(day)) } ?: khatma,
        now = if (isLatest(day)) now.copy(khatma = now.khatma + marked - unmarked.toSet()) else now,
    ).with(next)
}

private fun WirdRecord.tapped(command: WirdCommand.Widget): WirdRecord {
    val before = readOn(command.day).taps
    val taps = command.taps

    fun more(of: (WirdTaps) -> Int) = (of(taps) - of(before)).coerceAtLeast(0)
    val surahs = taps.surahs.filter { (surah, count) -> count > (before.surahs[surah] ?: 0) }
    val more =
        WirdCommand.Add(
            command.day,
            more { it.pages } - more { it.pagesBack },
            more { it.minutes } - more { it.minutesBack },
            more { it.tafsir } - more { it.tafsirBack },
            surahs.map { (surah, count) -> if (count % 2 == 0) -surah else surah },
        )
    if (taps == before) return this
    // A tap and the one that took it back leave nothing to add, and are taken in all the same.
    val after = if (more == WirdCommand.Add(command.day)) this else add(more)
    return after.run { with(readOn(command.day).copy(taps = before.with(taps))) }
}

/** The larger of each count: one that is behind, as after a backup was restored, is no tap taken back. */
private fun WirdTaps.with(other: WirdTaps) =
    WirdTaps(
        maxOf(pages, other.pages),
        maxOf(minutes, other.minutes),
        maxOf(tafsir, other.tafsir),
        maxOf(pagesBack, other.pagesBack),
        maxOf(minutesBack, other.minutesBack),
        maxOf(tafsirBack, other.tafsirBack),
        (surahs.keys + other.surahs.keys).associateWith { maxOf(surahs[it] ?: 0, other.surahs[it] ?: 0) },
    )

/** The pace a day's pages by hand are counted at: the reader's own, and the same all day so that undoing is exact. */
internal fun WirdRecord.handPace(read: WirdDay) = if (read.handPages > 0 && read.pace > 0) read.pace else pace(read.day)

/** Seconds a page added by hand counts for on [day]. */
fun WirdRecord.secondsByHand(day: Int): Int = handPace(readOn(day))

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
            stands -> portion(day)
            else -> day.asked
        }
    val at = days.binarySearchBy(day.day) { it.day }
    val next = day.copy(asked = asked)
    return copy(days = days.toMutableList().apply { if (at >= 0) this[at] = next else add(-at - 1, next) })
}

internal const val MINUTES_IN_DAY = 24 * 60
