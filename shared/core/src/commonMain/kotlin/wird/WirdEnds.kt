package com.haithamassoli.aywabayan.core.wird

// The days a khatma has to come, and the one it ends on.

/** The day a [khatma] read in quarters ends on when each day from [today] on is read; `null` as in [lastDay]. */
internal fun WirdRecord.lastByQuarters(
    khatma: WirdKhatma,
    today: Int,
): Int? {
    val quarters = khatma.quarters ?: return null
    val day = maxOf(today, khatma.from)
    val read = readOn(day)
    // Its own portion goes on from where the day began. What it read beyond that, or on a day of rest, is off the days
    // after it.
    val seen = if (days.lastOrNull()?.day == day) now.seen else emptySet()
    var open = khatma.openBefore(if (khatmaDays.asks(day)) read else WirdDay(day), seen)
    return if (khatma.left == 0) {
        day
    } else {
        readingDays(day).firstOrNull {
            open = open.drop(firstOfQuarters(open, quarters)).filter { it !in khatma.read }
            open.isEmpty()
        }
    }
}

/**
 * The last of [days] days of reading, the first of them on or after [from]; `null` when there are not as many. A khatma
 * can have no day to come: given up on one device and read on another, it is kept, and its days have ended.
 */
internal fun WirdRecord.lastDay(
    from: Int,
    days: Int,
): Int? = if (days <= 0) from else readingDays(from).elementAtOrNull(days - 1)

/** The days from [from] on that the khatma asks for something: without an end, unless its last goal asks for nothing. */
private fun WirdRecord.readingDays(from: Int): Sequence<Int> {
    val settled = maxOf(from, khatmaDays.maxOfOrNull { it.from } ?: from)
    val goesOn = (settled until settled + DAYS_IN_WEEK).any { khatmaDays.asks(it) }
    val days = if (goesOn) generateSequence(from) { it + 1 } else (from until settled).asSequence()
    return days.filter { asksOn(it) }
}

/** A pause without an end is left out: its days are named as if the reader came back today. */
private fun WirdRecord.asksOn(day: Int) = khatmaDays.asks(day) && pauseOn(day)?.until == null

/** The day the [khatma] ends on at [pace] pages a day of reading; `null` when that is years away. */
internal fun WirdRecord.lastAtPace(
    khatma: WirdKhatma,
    today: Int,
    pace: Double,
): Int? {
    var left = khatma.left.toDouble()
    val start = maxOf(khatma.from, if (readOn(today).khatma > 0) today + 1 else today)
    return (start..start + LONGEST_KHATMA).firstOrNull { day ->
        if (asksOn(day)) left -= pace
        left <= ALMOST_NOTHING
    }
}

private const val LONGEST_KHATMA = 3 * 366
private const val ALMOST_NOTHING = 1e-6
