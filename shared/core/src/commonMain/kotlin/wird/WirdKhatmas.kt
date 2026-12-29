package com.haithamassoli.aywabayan.core.wird

import com.haithamassoli.aywabayan.core.util.ceilDiv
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
    val portion =
        when {
            days > 0 -> minOf(ceilDiv(left, days), rate * MOST_CATCHING_UP)

            // Counted from where the day began, or the end of it would move along with the reader.
            quarters != null -> Quarters.pagesFrom(first + pages - left, quarters)

            else -> rate
        }
    return minOf(portion, left)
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
        khatma.portion(read, khatmaDays)
    }

/**
 * Takes the [pages] the khatma was waiting for: those from where it is up to a juz further than it has come. A reader on
 * page 100 who reads «الكهف» on a Friday has not reached it, and a khatma with holes in it would ask for fewer pages
 * later than there are to read.
 */
internal fun WirdKhatma?.reading(
    pages: Collection<Int>,
    day: Int,
): Pair<WirdKhatma?, Int> {
    if (this == null || day < from || finished != null) return this to 0
    var after: WirdKhatma = this
    for (page in pages.sorted()) {
        if (page in after.next..minOf(after.reached() + PAGES_IN_JUZ + 1, last)) after = after.withPage(page)
    }
    return after to after.read.size - read.size
}

/** The furthest page read without a juz missing before it. */
private fun WirdKhatma.reached(): Int {
    var reached = next - 1
    while (true) reached = (reached + PAGES_IN_JUZ + 1 downTo reached + 1).firstOrNull { it in read } ?: return reached
}

/**
 * With [page] read, and with it a page or two before it that was turned too soon to be counted: the reader who goes on
 * for two pages more has read them too, and «تابع القراءة» would lead back to them.
 */
private fun WirdKhatma.withPage(page: Int): WirdKhatma {
    val read = read + page
    val run = (page downTo next).takeWhile { it in read }
    val hole = (run.last() - 1 downTo next).takeWhile { it !in read }
    return copy(read = if (run.size >= GOES_ON && hole.size <= TURNED_SOON) read + hole else read)
}

/** Finished on [day] when nothing is left. */
internal fun WirdKhatma.closed(day: Int) = copy(finished = if (left == 0) finished ?: day else null)

/**
 * The page the khatma under way goes on from. `null` without one, before the day it begins on and once it is finished: a
 * pause is no end, and the page waits for the reader.
 */
fun WirdRecord.khatmaPage(today: Int): Int? = khatma?.takeIf { it.from <= today && it.finished == null }?.next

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
    /** Its pages in the mushaf, which are not all of it when only a juz or a surah was planned. */
    val first: Int,
    val last: Int,
) {
    /** «ختمت المصحف» is said of no other. */
    val whole: Boolean get() = first == 1 && last == MUSHAF_PAGES
}

/** The khatmas of the whole mushaf the reader finished, the last one too. */
val WirdRecord.khatmasDone: Int
    get() =
        khatmas.count { it.pages == MUSHAF_PAGES } +
            if (khatma?.finished != null && khatma.pages == MUSHAF_PAGES) 1 else 0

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
        first = khatma.first,
        last = khatma.last,
    )
}

private fun WirdRecord.expected(
    khatma: WirdKhatma,
    today: Int,
): Int? {
    val pace = khatmaPace(khatma, today)
    return when {
        khatma.finished != null || pace <= 0 -> khatma.finished

        // As planned: the days then end with their quarters, which no pace in pages tells.
        khatma.quarters != null && pace == khatma.rate.toDouble() -> lastByQuarters(khatma, today)

        else -> lastAtPace(khatma, today, pace)
    }
}

/** Pages on a day of reading, over the last two weeks; the plan while there are too few of them to tell. */
private fun WirdRecord.khatmaPace(
    khatma: WirdKhatma,
    today: Int,
): Double {
    val lately = maxOf(khatma.from, today - DAYS_OF_PACE) until today
    val scheduled = lately.count { khatmaDays.asks(it) && pauseOn(it) == null }
    if (scheduled < DAYS_TO_KNOW_PACE) return khatma.rate.toDouble()
    return lately.sumOf { readOn(it).khatma } / scheduled.toDouble()
}

/** How many times its plan a khatma with a day to finish by can ask for, to make up for days that were missed. */
const val MOST_CATCHING_UP = 2
internal const val TURNED_SOON = 2
private const val GOES_ON = 2
private const val WHOLE = 100
private const val DAYS_OF_PACE = 14
private const val DAYS_TO_KNOW_PACE = 3
