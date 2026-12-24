package com.haithamassoli.aywabayan.core.hifz

import kotlin.math.ceil

/**
 * The portion of [today]. The backbone is a round of everything memorized, in the order of the Quran, so that nothing
 * is ever left out; a share of the time goes first to what was memorized lately and to what is weak. Scheduling each
 * page by a due date of its own, as flashcards do, let pages wait for months whenever more was due than there was
 * time for. Days missed leave no debt: the portion is always worked out from today, within the reader's time.
 *
 * [kept] are items already recited today, which stay.
 */
internal fun HifzRecord.portion(
    today: Int,
    mode: HifzDayMode,
    kept: List<HifzItem> = emptyList(),
): HifzDay {
    if (plan.paused || mode == HifzDayMode.REST) return HifzDay(today, mode, items = kept)
    return HifzDay(
        today,
        mode,
        items =
            kept + if (mode == HifzDayMode.LIGHT) lightItems(today, kept) else items(today, kept),
    )
}

/** Five minutes of what matters most: no night, no lesson, and no page put aside for the round. */
private fun HifzRecord.lightItems(
    today: Int,
    kept: List<HifzItem>,
): List<HifzItem> {
    val picker = Picker(this, today, takenOn(today, kept))
    val budget = lightLines() - kept.spent
    val first = picker.repairs(budget, budget)
    return first + picker.round(budget - first.sumOf { it.lines })
}

private fun HifzRecord.items(
    today: Int,
    kept: List<HifzItem>,
): List<HifzItem> {
    val picker = Picker(this, today, takenOn(today, kept))
    val budget = dailyLines(today) - kept.spent
    val nights = picker.night()
    val floor = if (kept.any { it.part == HifzPart.ROUND }) 0 else roundFloor(budget, today)
    val first = picker.repairs(budget, budget - floor)
    val round =
        plan.cycle?.let { picker.cycleRound(cycleDays(it), kept) }
            // A fixed round is a promise: the rest comes on top of it, not out of it.
            ?: picker.round(budget - first.sumOf { it.lines })
    val learned = kept.filter { it.part == HifzPart.NEW }.sumOf { it.lines }
    return nights + first + round + lesson(today, plan.newLines - learned)
}

/** The units not to ask for: also those recited today without being asked for. */
private fun HifzRecord.takenOn(
    today: Int,
    kept: List<HifzItem>,
): MutableSet<Int> = (kept.map { it.unit } + units.filter { it.state.last == today }.map { it.id }).toMutableSet()

/** The nights are recited whatever the time of the day is, and a lesson has a time of its own. */
private val List<HifzItem>.spent: Int
    get() = filter { it.part != HifzPart.NEW && it.part != HifzPart.NIGHT }.sumOf { it.lines }

/**
 * What is kept for the round before anything else is chosen: a page, or a page every other day when there is no time
 * for two. Without it a slow reader's recent pages would take all the time, and the old ones would never come.
 */
private fun roundFloor(
    budget: Int,
    today: Int,
): Int = if (budget >= 2 * PAGE_LINES || today % 2 == 0) PAGE_LINES else 0

internal val HifzItem.lines: Int get() = MushafUnits.all[unit].lines(from, to)

/** What the reader has time to review on a day of the plan. */
internal fun HifzRecord.dailyLines(today: Int): Int {
    val cycle = plan.cycle ?: return linesIn(plan.minutes)
    val pool = roundUnits(today).sumOf { it.lines }
    val days = cycleDays(cycle)
    return (pool + days - 1) / days
}

/** The days of the plan in a round of [cycle] days. */
private fun HifzRecord.cycleDays(cycle: Int): Int =
    (cycle * plan.weekdays.size.coerceAtLeast(1) / DAYS_IN_WEEK).coerceAtLeast(1)

private fun HifzRecord.lightLines() = linesIn(LIGHT_MINUTES)

internal fun HifzRecord.linesIn(minutes: Int): Int =
    (minutes * SECONDS_IN_MINUTE * PAGE_LINES / plan.secondsPerPage).coerceAtLeast(1)

internal fun HifzRecord.minutesFor(lines: Int): Int =
    ceil(lines.toDouble() * plan.secondsPerPage / PAGE_LINES / SECONDS_IN_MINUTE).toInt()

/** What the round goes over: all that is memorized and not forgotten, or only the pages of a goal still to come. */
internal fun HifzRecord.roundUnits(today: Int): List<HifzUnit> {
    val known = units.filter { it.state.strength != HifzStrength.LOST && it.state.unclaimedLoss }
    val goal = plan.goal?.takeIf { today <= it.lastDay } ?: return known
    return known.filter { it.mushaf.page in goal.firstPage..goal.lastPage }.ifEmpty { known }
}

private val HifzState.unclaimedLoss get() = strength != HifzStrength.UNTESTED || claim != HifzStrength.LOST

internal const val LIGHT_MINUTES = 5
private const val SECONDS_IN_MINUTE = 60
