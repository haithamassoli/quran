package com.haithamassoli.aywabayan.core.wird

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
    val before = khatma?.finished?.let { maxOf(it + 1, khatma.from) }
    // A page read earlier today is not of the new one, until it is read again.
    val khatma = WirdKhatma(from, read = (1 until command.at.coerceIn(1, MUSHAF_PAGES)).toSet())
    return archived()
        .run {
            if (before != null &&
                before < from
            ) {
                withGoal(WirdKind.KHATMA, WirdGoal(before, ended = true))
            } else {
                this
            }
        }.run {
            if (before == null && from > today) ended(WirdKind.KHATMA, free) else this
        }.copy(khatma = khatma, now = now.copy(ahead = emptySet()))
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
    val placed = if (moved === khatma) this else copy(khatma = moved).without(khatma.read - moved.read, today)
    return if (khatma.from <= today) {
        placed.scheduled(command.plan, today)
    } else {
        // Not begun: the day it would have begun on asks for nothing when it begins later.
        val free = freeFrom(today)
        val from = maxOf(command.from ?: khatma.from, free)
        placed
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
    val end = plan.end?.coerceAtLeast(from)
    val days = end?.let { last -> (from..last).count { next.khatmaDays.asks(it) }.coerceAtLeast(1) }
    val rate = if (days == null) plan.rate else ceilDiv(khatma.left.coerceAtLeast(1), days)
    return next.copy(khatma = khatma.copy(end = end, rate = rate.coerceIn(1, khatma.pages)))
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
    val from = pauses.lastOrNull { today in it }?.from ?: today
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
