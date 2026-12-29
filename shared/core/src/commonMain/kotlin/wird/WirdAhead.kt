package com.haithamassoli.aywabayan.core.wird

import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.util.ceilDiv
import kotlinx.serialization.Serializable

/**
 * What the khatma asks of a [day] to come: [pages] from [first] to [last], and the ayahs they begin and end with. They
 * are fewer than the pages between the two when some of those were read already.
 */
@Serializable
data class WirdAhead(
    val day: Int,
    val first: Int,
    val last: Int,
    val pages: Int,
    val fromSurah: Int,
    val fromAyah: Int,
    val toSurah: Int,
    val toAyah: Int,
)

/** The next [count] days of the khatma, each as it will be once the days before it were read. */
fun khatmaAhead(
    record: WirdRecord,
    today: Int,
    count: Int,
): List<WirdAhead> {
    val days = mutableListOf<WirdAhead>()
    var after = record
    var day = maxOf(today, record.khatma?.from ?: return days)
    val farthest = (record.pauseOn(day)?.until ?: day) + FARTHEST_AHEAD
    while (days.size < count && day <= farthest) {
        val khatma = after.khatma?.takeIf { it.finished == null } ?: break
        val left = after.stand(WirdKind.KHATMA, after.readOn(day), day).takeIf { it.pending }?.left ?: 0
        val pages = (khatma.first..khatma.last).filter { it !in khatma.read }.take(left)
        if (pages.isNotEmpty()) {
            days += ahead(day, pages)
            after = after.after(WirdCommand.Add(day, pages.size), day)
        }
        day++
    }
    return days
}

private fun ahead(
    day: Int,
    pages: List<Int>,
): WirdAhead {
    val from = MushafUnits.ofPage(pages.first()).first()
    val to = MushafUnits.ofPage(pages.last()).last()
    return WirdAhead(day, pages.first(), pages.last(), pages.size, from.surah, from.firstAyah, to.surah, to.lastAyah)
}

/** One way to bring a late khatma back in order, and what it comes to. */
@Serializable
data class WirdWay(
    val command: WirdCommand.Plan,
    /** Pages of the first day with some left to read: today, or the next day of reading once today is done. */
    val rate: Int,
    val end: Int,
)

/** A khatma that will not be finished by its day, and the ways out. */
@Serializable
data class WirdLate(
    /** Pages a day as it is planned. */
    val rate: Int,
    /** The day it was to be finished by. */
    val end: Int,
    /** More a day, for the same day; `null` when that is more than anyone is offered, or no more than it is now. */
    val raise: WirdWay?,
    /** A later day, for the same amount. */
    val move: WirdWay,
)

/**
 * `null` while the khatma can still be finished by its day: what is missed is spread over the days left by itself
 * ([MOST_CATCHING_UP]), and the reader has nothing to decide until that is no longer enough. `null` as well for one
 * without a day of reading to come ([lastDay]), which no other day would finish.
 */
fun khatmaLate(
    record: WirdRecord,
    today: Int,
): WirdLate? {
    val khatma = record.khatma?.takeIf { it.finished == null && it.from <= today && record.pauseOn(today) == null }
    val end = khatma?.end ?: return null
    val readToday = record.readOn(today).khatma
    val days = (today..end).count { record.khatmaDays.asks(it) }
    val most = khatma.rate * MOST_CATCHING_UP
    // What today read beyond the most it can ask for, or on a day of rest, is off the days after it already.
    val ofToday = if (record.khatmaDays.asks(today)) minOf(readToday, most) else 0
    val late = days * most < khatma.left + ofToday
    // Today still has the rest of its portion, and nothing once that is read.
    val open = readToday < khatma.rate && record.khatmaDays.asks(today)
    val left = khatma.left + if (open) readToday else 0
    val later = record.lastDay(if (open) today else today + 1, ceilDiv(left, khatma.rate))?.takeIf { late }
    return later?.let { record.finishingBy(it, today) }?.let { move ->
        val raise = if (days == 0) null else record.finishingBy(end, today)
        WirdLate(khatma.rate, end, raise?.takeIf { it.rate in khatma.rate + 1..MOST_PAGES }, move)
    }
}

/** The khatma there is with another day to finish [by], on the same days of the week. */
private fun WirdRecord.finishingBy(
    by: Int,
    today: Int,
): WirdWay? {
    val amounts = goalOn(WirdKind.KHATMA, today)?.amounts.orEmpty()
    val command =
        WirdCommand.Plan(
            WirdKhatmaPlan(end = by, weekdays = amounts.indices.filter { amounts[it] > 0 }.toSet()),
        )
    val after = after(command, today)
    // Not the rate of the plan: a day that read more than its part leaves less to the days after it.
    val next = (today..by).firstOrNull { after.stand(WirdKind.KHATMA, after.readOn(it), today).pending } ?: return null
    return WirdWay(command, after.portion(after.readOn(next)), by)
}

/** Three juz a day, as in the quickest khatma that is offered. */
private const val MOST_PAGES = 3 * PAGES_IN_JUZ
private const val FARTHEST_AHEAD = 60
