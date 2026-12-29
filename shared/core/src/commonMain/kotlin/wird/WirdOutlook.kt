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
    /** The day a khatma ends when every day is read; `null` as well while it is paused without a day to come back. */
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
    val from = khatmaFrom(khatma, today)
    val target = portion(readOn(from))
    // What was read of it today is of today's portion, and no more of it than that portion takes.
    val left = khatma.left + if (from == today) minOf(readOn(today).khatma, target) else 0
    val end = if (stoppedOn(today)) null else khatmaEnd(khatma, from, target, left)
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

/** The next day the [khatma] asks for something: not today once its portion is read, as the days after it can have less. */
private fun WirdRecord.khatmaFrom(
    khatma: WirdKhatma,
    today: Int,
): Int {
    val first = firstDay(maxOf(khatma.from, backOn(today))) { khatmaDays.asks(it) }
    val done = first == today && khatma.left > 0 && readOn(today).let { it.khatma >= portion(it) }
    return if (done) firstDay(today + 1) { khatmaDays.asks(it) } else first
}

/** The day the [khatma] ends on, when it has [left] pages and asks for [target] of them on the day [from]. */
private fun WirdRecord.khatmaEnd(
    khatma: WirdKhatma,
    from: Int,
    target: Int,
    left: Int,
): Int? {
    // Every day after the first asks for a page at least: fewer pages than days end before the day that was planned.
    val most = 1 + left - target
    val days = khatma.end?.let { last -> (from..last).count { khatmaDays.asks(it) } } ?: 0
    return when {
        khatma.quarters != null -> lastByQuarters(khatma, from)

        // Not the day that was planned itself, which can be one without reading.
        days * target >= left -> lastDay(from, minOf(days, most))

        // A pause can leave fewer days than the pages need: it goes on after them, as much a day as was planned.
        else -> lastDay(from, days + ceilDiv(left - days * target, khatma.rate))
    }
}

/** [today], or the day the wirds come back when they are paused until one. */
private fun WirdRecord.backOn(today: Int): Int = pauseOn(today)?.until ?: today

private inline fun firstDay(
    from: Int,
    asks: (Int) -> Boolean,
): Int = (from until from + DAYS_IN_WEEK).firstOrNull(asks) ?: from

/** [target] pages over the five prayers; `null` for fewer pages than there are prayers. */
fun prayerPages(target: Int): Int? = if (target < PRAYERS) null else ceilDiv(target, PRAYERS)
