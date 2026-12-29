package com.haithamassoli.aywabayan.core.wird

import com.haithamassoli.aywabayan.core.util.ceilDiv

// What a khatma asks of a day.

/**
 * The pages of the day [read]. With a day to finish by, what is left is spread over the days left, but never to more
 * than twice the plan: beyond that the finish moves instead, as a portion nobody can read is one nobody starts.
 */
internal fun WirdRecord.portion(read: WirdDay): Int {
    val khatma = khatma ?: return 0
    // What its quarters need: which pages the day began with, and not only how many.
    val seen = if (days.lastOrNull()?.day == read.day) now.seen else emptySet()
    return khatma.portion(read, khatmaDays, seen)
}

private fun WirdKhatma.portion(
    read: WirdDay,
    schedule: List<WirdGoal>,
    seen: Set<Int>,
): Int {
    val day = read.day
    if (day < from) return 0
    val left = minOf(left + read.khatma, pages)
    val days = end?.takeIf { it >= day }?.let { last -> (day..last).count { schedule.asks(it) } } ?: 0
    val portion =
        when {
            days > 0 -> minOf(ceilDiv(left, days), rate * MOST_CATCHING_UP)
            quarters != null -> firstOfQuarters(openBefore(read, seen), quarters)
            else -> rate
        }
    return minOf(portion, left)
}

/** How many of the [open] pages a day of [quarters] takes: those up to the end of its last one. */
internal fun firstOfQuarters(
    open: List<Int>,
    quarters: Int,
): Int = open.firstOrNull()?.let { at -> open.takeWhile { it < at + Quarters.pagesFrom(at, quarters) }.size } ?: 0

/**
 * The pages that were left when the day [read] began, or the end of its portion would move along with the reader. The
 * day knows how many it took, and [seen] or its own marks which: the furthest of those, as one read again was no new
 * one. A page turned too soon is in neither, and comes before the page to go on from.
 */
internal fun WirdKhatma.openBefore(
    read: WirdDay,
    seen: Set<Int>,
): List<Int> {
    val told = (seen + read.hand).filter { it in this.read }.sortedDescending().take(read.khatma)
    val before = (next - 1 downTo first).filter { it !in told }.take(read.khatma - told.size)
    val ofDay = (told + before).toSet()
    return (first..last).filter { it !in this.read || it in ofDay }
}

internal fun List<WirdGoal>.asks(day: Int): Boolean = (inForce(day)?.on(day) ?: 0) > 0

/** What the khatma asked of a day of reading: kept with the day, and for one that was missed as on the day before it. */
internal fun WirdRecord.askedOn(
    read: WirdDay,
    today: Int,
): Int =
    if (khatma == null || read.day < maxOf(today, khatma.from)) {
        // Found by halves: «تقدّمي» asks this of every day of years, and from the latest day on it would go through them.
        val before = days.binarySearchBy(read.day) { it.day }.let { if (it < 0) -(it + 1) else it }
        read.asked.takeIf { it > 0 }
            ?: days.subList(0, before).lastOrNull { it.asked > 0 }?.asked
            ?: khatma?.rate
            ?: 1
    } else {
        portion(read)
    }

/** How many times its plan a khatma with a day to finish by can ask for, to make up for days that were missed. */
const val MOST_CATCHING_UP = 2
