package com.haithamassoli.aywabayan.core.wird

import kotlinx.serialization.Serializable

// What a khatma asks of a day, the pages it takes, and when it ends.

/**
 * The pages of the day [read]. With a day to finish by, what is left is spread over the days left, but never to more
 * than twice the plan: beyond that the finish moves instead, as a portion nobody can read is one nobody starts.
 */
internal fun WirdKhatma.portion(
    read: WirdDay,
    schedule: List<WirdGoal>,
): Int {
    val day = read.day
    if (day < from) return 0
    val left = minOf(left + read.khatma, pages)
    val days = end?.takeIf { it >= day }?.let { last -> (day..last).count { schedule.asks(it) } } ?: 0
    val portion = if (days == 0) rate else minOf(ceilDiv(left, days), rate * MOST_CATCHING_UP)
    return minOf(portion, left)
}

internal fun List<WirdGoal>.asks(day: Int): Boolean =
    lastOrNull { it.from <= day }?.let { !it.ended && it.on(day) > 0 } == true

internal fun ceilDiv(
    a: Int,
    b: Int,
): Int = (a + b - 1) / b

/**
 * Takes the [pages] the khatma was waiting for: those from where it is up to a juz further. A reader on page 100 who
 * reads «الكهف» on a Friday has not reached it, and a khatma with holes in it would ask for fewer pages later than
 * there are to read.
 */
internal fun WirdKhatma?.reading(
    pages: List<Int>,
    day: Int,
): Pair<WirdKhatma?, Int> {
    if (this == null || day < from || finished != null) return this to 0
    var after: WirdKhatma = this
    for (page in pages.sorted()) {
        if (page in after.next..after.next + PAGES_IN_JUZ && page <= last) after = after.copy(read = after.read + page)
    }
    return after.closed(day) to after.read.size - read.size
}

internal fun WirdKhatma.closed(day: Int) = copy(finished = if (left == 0) finished ?: day else null)

/** Where [WirdRecord.khatma] stands. */
@Serializable
data class WirdKhatmaView(
    val from: Int,
    val read: Int,
    val pages: Int,
    val left: Int,
    /** The page to go on from. */
    val next: Int,
    /** Out of a hundred; 100 only when all of it is read. */
    val percent: Int,
    /** The day it would be finished on at the reader's pace; `null` when they read none of it for two weeks. */
    val expected: Int?,
    val end: Int?,
    val finished: Int?,
)

fun khatmaView(
    record: WirdRecord,
    today: Int,
): WirdKhatmaView? {
    val khatma = record.khatma ?: return null
    return WirdKhatmaView(
        from = khatma.from,
        read = khatma.read.size,
        pages = khatma.pages,
        left = khatma.left,
        next = khatma.next,
        percent = khatma.read.size * WHOLE / khatma.pages,
        expected = record.expected(khatma, today),
        end = khatma.end,
        finished = khatma.finished,
    )
}

private fun WirdRecord.expected(
    khatma: WirdKhatma,
    today: Int,
): Int? {
    val pace = khatmaPace(khatma, today)
    if (khatma.finished != null || pace <= 0) return khatma.finished
    var left = khatma.left.toDouble()
    val start = maxOf(khatma.from, if (readOn(today).khatma > 0) today + 1 else today)
    return (start..start + LONGEST_KHATMA).firstOrNull { day ->
        if (khatmaDays.asks(day)) left -= pace
        left <= ALMOST_NOTHING
    }
}

/** Pages on a day of reading, over the last two weeks; the plan while there are too few of them to tell. */
private fun WirdRecord.khatmaPace(
    khatma: WirdKhatma,
    today: Int,
): Double {
    val lately = maxOf(khatma.from, today - DAYS_OF_PACE) until today
    val scheduled = lately.count { khatmaDays.asks(it) && pauses.none { pause -> it in pause } }
    if (scheduled < DAYS_TO_KNOW_PACE) return khatma.rate.toDouble()
    return lately.sumOf { readOn(it).khatma } / scheduled.toDouble()
}

private const val MOST_CATCHING_UP = 2
private const val WHOLE = 100
private const val DAYS_OF_PACE = 14
private const val DAYS_TO_KNOW_PACE = 3
private const val LONGEST_KHATMA = 3 * 366
private const val ALMOST_NOTHING = 1e-6
