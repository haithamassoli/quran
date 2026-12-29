package com.haithamassoli.aywabayan.core.wird

import com.haithamassoli.aywabayan.core.util.ceilDiv
import kotlinx.serialization.Serializable

/** What a plan comes to, told before the reader begins it. */
@Serializable
data class WirdOutlook(
    val kind: WirdKind,
    val surah: Int? = null,
    /** The first day it asks for something. */
    val from: Int,
    /** What [target] counts: pages or minutes. */
    val pages: Boolean,
    /** What a day asks for; 0 for an open wird. */
    val target: Int,
    /** The day a khatma ends when every day is read. */
    val end: Int? = null,
    /** The days from [from] to [end]. */
    val days: Int? = null,
    /** Pages after each prayer, when a day has enough of them to divide. */
    val prayer: Int? = null,
    /** The page a khatma goes on from, unless it begins at its first. */
    val at: Int? = null,
    /** There is a wird already that this changes. */
    val changes: Boolean = false,
    /** It takes the place of a khatma the reader is in the middle of, whose place is lost. */
    val drops: Boolean = false,
    /** The wirds are paused, and it asks for nothing before they come back. */
    val paused: Boolean = false,
)

/** What [command] would come to; `null` for one that sets no wird. */
fun wirdOutlook(
    record: WirdRecord,
    command: WirdCommand,
    today: Int,
): WirdOutlook? {
    val after = record.after(command, today)
    return when (command) {
        is WirdCommand.Goal -> after.goalOutlook(record, command.kind, today)
        is WirdCommand.Surah -> after.surahOutlook(record, command.surah, today)
        is WirdCommand.Khatma, is WirdCommand.Plan -> after.khatmaOutlook(record, command is WirdCommand.Khatma, today)
        else -> null
    }
}

private fun WirdRecord.goalOutlook(
    before: WirdRecord,
    kind: WirdKind,
    today: Int,
): WirdOutlook? =
    goalOn(kind, today)?.let { goal ->
        val pages = goal.unit == WirdUnit.PAGES
        val target = if (goal.unit == WirdUnit.OPEN) 0 else goal.amounts.max()
        WirdOutlook(
            kind,
            from = firstDay(backOn(today)) { target == 0 || goal.on(it) > 0 },
            pages = pages,
            target = target,
            prayer = prayerPages(target).takeIf { pages },
            changes = before.goalOn(kind, today) != null,
            paused = pauseOn(today) != null,
        )
    }

private fun WirdRecord.surahOutlook(
    before: WirdRecord,
    surah: Int,
    today: Int,
): WirdOutlook? =
    surahDays(surah, today).takeIf { it.isNotEmpty() }?.let { days ->
        WirdOutlook(
            WirdKind.SURAH,
            surah,
            from = firstDay(backOn(today)) { weekdayOf(it) in days },
            pages = true,
            target = surahPages(surah).count(),
            changes = before.surahDays(surah, today).isNotEmpty(),
            paused = pauseOn(today) != null,
        )
    }

private fun WirdRecord.khatmaOutlook(
    before: WirdRecord,
    new: Boolean,
    today: Int,
): WirdOutlook? {
    val khatma = khatma ?: return null
    val from = firstDay(maxOf(khatma.from, backOn(today))) { khatmaDays.asks(it) }
    val target = khatma.portion(readOn(from), khatmaDays)
    // What was read of it today is of today's portion, and no more of it than that portion takes.
    val left = khatma.left + if (from == today) minOf(readOn(today).khatma, target) else 0
    // Every day after the first asks for a page at least: fewer pages than days end before the day that was planned.
    val most = 1 + left - target
    val days = khatma.end?.let { last -> (from..last).count { khatmaDays.asks(it) } } ?: 0
    val end =
        if (khatma.quarters != null) {
            lastByQuarters(khatma, from)
        } else if (days * target >= left) {
            // Not the day that was planned itself, which can be one without reading.
            lastDay(from, minOf(days, most))
        } else {
            // A pause can leave fewer days than the pages need: it goes on after them, as much a day as was planned.
            lastDay(from, days + ceilDiv(left - days * target, khatma.rate))
        }
    val current = before.khatma?.takeIf { it.finished == null }
    return WirdOutlook(
        WirdKind.KHATMA,
        from = from,
        pages = true,
        target = target,
        end = end,
        days = end?.let { it - from + 1 },
        prayer = prayerPages(target),
        at = khatma.next.takeIf { it > khatma.first },
        changes = current != null && !new,
        drops = current != null && new && current.read.isNotEmpty(),
        paused = pauseOn(today) != null,
    )
}

/** [today], or the day the wirds come back when they are paused until one. */
private fun WirdRecord.backOn(today: Int): Int = pauseOn(today)?.until ?: today

/** The day a [khatma] read in quarters ends on when each day from [today] on is read; `null` as in [lastDay]. */
internal fun WirdRecord.lastByQuarters(
    khatma: WirdKhatma,
    today: Int,
): Int? {
    val quarters = khatma.quarters ?: return null
    val day = maxOf(today, khatma.from)
    val read = khatma.first + khatma.read.size
    // What today read is of its own portion, which goes on from where the day began. What it read beyond that, or on a
    // day of rest, is off the days after it.
    var page = if (khatmaDays.asks(day)) read - readOn(day).khatma else read
    return if (read > khatma.last) {
        day
    } else {
        readingDays(day).firstOrNull {
            page = maxOf(page + Quarters.pagesFrom(page, quarters), read)
            page > khatma.last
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
    return days.filter { khatmaDays.asks(it) }
}

private inline fun firstDay(
    from: Int,
    asks: (Int) -> Boolean,
): Int = (from until from + DAYS_IN_WEEK).firstOrNull(asks) ?: from

/** [target] pages over the five prayers; `null` for fewer pages than there are prayers. */
fun prayerPages(target: Int): Int? = if (target < PRAYERS) null else ceilDiv(target, PRAYERS)

internal fun WirdRecord.lastAtPace(
    khatma: WirdKhatma,
    today: Int,
    pace: Double,
): Int? {
    var left = khatma.left.toDouble()
    val start = maxOf(khatma.from, if (readOn(today).khatma > 0) today + 1 else today)
    return (start..start + LONGEST_KHATMA).firstOrNull { day ->
        if (khatmaDays.asks(day)) left -= pace
        left <= ALMOST_NOTHING
    }
}

private const val LONGEST_KHATMA = 3 * 366
private const val ALMOST_NOTHING = 1e-6
