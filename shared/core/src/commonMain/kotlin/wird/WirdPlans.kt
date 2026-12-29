package com.haithamassoli.aywabayan.core.wird

import com.haithamassoli.aywabayan.core.util.ceilDiv

/*
 * The commands that change what is asked of the reader. Each says something of today and the days after it, and leaves
 * the days before as they were.
 */

/** [goal] in place of whatever was set for the same day or later: two changes on one day leave one version. */
internal fun WirdRecord.withGoal(
    kind: WirdKind,
    goal: WirdGoal,
): WirdRecord {
    val goals = goals(kind).filter { it.from < goal.from } + goal
    return when (kind) {
        WirdKind.KHATMA -> copy(khatmaDays = goals)

        WirdKind.READING -> copy(reading = goals)

        WirdKind.TAFSIR -> copy(tafsir = goals)

        // Which of them, only [withSurah] is told.
        WirdKind.SURAH -> this
    }
}

internal fun WirdRecord.ended(
    kind: WirdKind,
    today: Int,
): WirdRecord {
    if (kind != WirdKind.KHATMA) return withGoal(kind, WirdGoal(today, ended = true))
    // The day a khatma was finished on stays done.
    val from = maxOf(today, khatma?.finished?.plus(1) ?: today)
    return archived().copy(khatma = null).withGoal(kind, WirdGoal(from, ended = true))
}

internal fun WirdRecord.begun(
    command: WirdCommand.Khatma,
    today: Int,
): WirdRecord {
    val free = freeFrom(today)
    val from = maxOf(command.from, free)
    // From this day until it begins nothing is asked for. A day the one before has its portion of stays done; else what
    // is left of it could no longer be read, as the pages of the new one only count from its first day.
    val stays = stand(WirdKind.KHATMA, readOn(today), today).state == WirdState.DONE
    val gap = khatma?.finished?.let { maxOf(it + 1, khatma.from) } ?: if (stays) free else today
    // A page read earlier today is not of the new one, until it is read again.
    val last = command.last.coerceIn(1, MUSHAF_PAGES)
    val first = command.first.coerceIn(1, last)
    val khatma = WirdKhatma(from, first, last, read = (first until command.at.coerceIn(first, last)).toSet())
    return archived()
        .run { if (gap < from) withGoal(WirdKind.KHATMA, WirdGoal(gap, ended = true)) else this }
        .copy(khatma = khatma, now = now.copy(ahead = emptySet()))
        .scheduled(command.plan, from)
}

/** Pages read today belong to the khatma they were read in, so one that follows on the same day starts tomorrow. */
private fun WirdRecord.freeFrom(today: Int) = if (readOn(today).khatma > 0) today + 1 else today

internal fun WirdRecord.planned(
    command: WirdCommand.Plan,
    today: Int,
): WirdRecord {
    val khatma = khatma ?: return this
    val moved =
        command.at?.coerceIn(khatma.first, khatma.last)?.takeIf { it != khatma.next }?.let { at ->
            khatma.copy(read = (khatma.first until at).toSet(), finished = null)
        } ?: khatma
    return if (khatma.from <= today) {
        val placed = if (moved === khatma) this else copy(khatma = moved).without(khatma.read - moved.read, today)
        placed.scheduled(command.plan, today)
    } else {
        // Not begun: the day it would have begun on asks for nothing when it begins later. What today read was of the one
        // before it, whichever page this one begins at.
        val free = freeFrom(today)
        val from = maxOf(command.from ?: khatma.from, free)
        this
            .withGoal(WirdKind.KHATMA, WirdGoal(free, ended = true))
            .copy(khatma = moved.copy(from = from))
            .scheduled(command.plan, from)
    }
}

/**
 * After the reader said which page they are at: the pages read are those before it, and [gone] are to be read again,
 * so today did not read them for the khatma. Undoing an earlier day would open holes in what is before the page.
 */
private fun WirdRecord.without(
    gone: Set<Int>,
    today: Int,
) = copy(
    now = now.copy(ahead = emptySet()),
    days =
        days.map {
            val khatma = if (it.day == today) (it.khatma - gone.size).coerceAtLeast(0) else it.khatma
            it.copy(khatma = khatma, hand = emptySet())
        },
)

private fun WirdRecord.scheduled(
    plan: WirdKhatmaPlan,
    from: Int,
): WirdRecord {
    val amounts = List(DAYS_IN_WEEK) { if (it in plan.weekdays || plan.weekdays.isEmpty()) 1 else 0 }
    val next = withGoal(WirdKind.KHATMA, WirdGoal(from, WirdUnit.PAGES, amounts))
    val khatma = next.khatma ?: return next
    // A day to finish by comes no sooner than the first day it is read on.
    val first = (from until from + DAYS_IN_WEEK).first { next.khatmaDays.asks(it) }
    val end = plan.end?.coerceAtLeast(first)
    val days = end?.let { last -> (from..last).count { next.khatmaDays.asks(it) }.coerceAtLeast(1) }
    val quarters = plan.quarters?.coerceIn(1, Quarters.COUNT)?.takeIf { end == null }
    // What was read of it on the first day is of that day's portion ([portion]), which would else be done too soon.
    val left = khatma.left + if (next.khatmaDays.asks(from)) readOn(from).khatma else 0
    val rate =
        when {
            days != null -> ceilDiv(left.coerceAtLeast(1), days)
            quarters != null -> Quarters.pages(quarters)
            else -> plan.rate
        }
    return next.copy(khatma = khatma.copy(end = end, rate = rate.coerceIn(1, khatma.pages), quarters = quarters))
}

/** A finished khatma moves to the list when another takes its place. */
private fun WirdRecord.archived(): WirdRecord {
    val day = khatma?.finished ?: return this
    return copy(khatmas = khatmas + WirdFinished(khatma.from, day, khatma.pages))
}

internal fun WirdRecord.paused(
    today: Int,
    days: Int?,
): WirdRecord {
    val from = pauseOn(today)?.from ?: today
    return resumed(today).run {
        copy(
            pauses =
                pauses.filter { it.from != from } + WirdPause(from, days?.let { today + it }),
        )
    }
}

internal fun WirdRecord.resumed(today: Int): WirdRecord =
    copy(pauses = pauses.filter { it.from < today }.map { if (today in it) it.copy(until = today) else it })

fun WirdRecord.pauseOn(day: Int): WirdPause? = pauses.lastOrNull { day in it }
