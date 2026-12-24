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
    if (plan.paused || mode == HifzDayMode.REST) return HifzDay(today, mode, kept)
    val taken = kept.mapTo(mutableSetOf()) { it.unit }
    // Something recited today without being asked for need not be recited again.
    units.filter { it.state.last == today }.mapTo(taken) { it.id }
    val picker = Picker(this, today, taken)
    val spent = kept.filter { it.part != HifzPart.NEW }.sumOf { it.lines }
    val budget = (if (mode == HifzDayMode.LIGHT) lightLines() else dailyLines(today)) - spent
    val nights = if (mode == HifzDayMode.LIGHT) emptyList() else picker.night()
    val recent = picker.recent((budget * RECENT_SHARE).toInt())
    val weak = picker.weak((budget * if (plan.path == HifzPath.RESTORE) RESTORE_SHARE else WEAK_SHARE).toInt())
    // A fixed round is a promise: the repairs come on top of it, not out of it.
    val rest = budget - recent.sumOf { it.lines } - if (plan.cycle == null) weak.sumOf { it.lines } else 0
    val round = picker.round(rest)
    val fresh = if (mode == HifzDayMode.LIGHT || kept.any { it.part == HifzPart.NEW }) emptyList() else lesson(today)
    return HifzDay(today, mode, kept + nights + recent + weak + round + fresh)
}

internal val HifzItem.lines: Int get() = MushafUnits.all[unit].lines(from, to)

/** What the reader has time to review on a day of the plan. */
internal fun HifzRecord.dailyLines(today: Int): Int {
    val cycle = plan.cycle ?: return linesIn(plan.minutes)
    val pool = roundUnits(today).sumOf { it.lines }
    val days = (cycle * plan.weekdays.size.coerceAtLeast(1) / DAYS_IN_WEEK).coerceAtLeast(1)
    return (pool + days - 1) / days
}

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

internal val HifzGoal.lastDay: Int get() = if (kind == HifzGoalKind.TARAWEEH) day + nights - 1 else day

/** The units of night [night] (from 1), the lines of all the nights shared out evenly. */
internal fun HifzGoal.night(night: Int): List<MushafUnit> {
    if (kind != HifzGoalKind.TARAWEEH || night !in 1..nights) return emptyList()
    val all = (firstPage..lastPage).flatMap(MushafUnits::ofPage)
    val total = all.sumOf { it.lines() }
    var before = 0
    return all.filter { unit ->
        val middle = before + unit.lines() / 2
        before += unit.lines()
        middle * nights / total == night - 1
    }
}

private class Picker(
    private val record: HifzRecord,
    private val today: Int,
    private val taken: MutableSet<Int>,
) {
    fun night(): List<HifzItem> {
        val goal = record.plan.goal ?: return emptyList()
        val night = today - goal.day + 1
        val tonight = goal.night(night).mapTo(mutableSetOf()) { it.id }
        return record.units
            .filter { it.id in tonight && taken.add(it.id) }
            .map { it.item(HifzPart.NIGHT, HifzReason.NIGHT, night) }
    }

    fun recent(lines: Int): List<HifzItem> =
        record.recentDue(today).filter { it.id !in taken }.upTo(lines).map {
            it.item(HifzPart.RECENT, HifzReason.MEMORIZED, today - (it.state.since ?: today))
        }

    fun weak(lines: Int): List<HifzItem> =
        record.units
            .filter { it.id !in taken && it.state.weak > 0 && it.overdue(it.state.weak) >= 1 }
            // What is nearest to memory comes back soonest, so it is repaired first.
            .sortedWith(compareByDescending<HifzUnit> { it.nearness }.thenByDescending { it.overdue(it.state.weak) })
            .upTo(lines)
            .map {
                val state = it.state
                if (state.faults > 0) {
                    it.item(HifzPart.WEAK, HifzReason.FAULTS, state.faults)
                } else {
                    it.item(HifzPart.WEAK, HifzReason.CLAIMED)
                }
            }

    /** The next units of the round from where it stopped, at least a week for all of it however little there is. */
    fun round(lines: Int): List<HifzItem> {
        val pool = record.roundUnits(today).filter { it.state.step >= HIFZ_STEPS }
        if (pool.isEmpty() || lines <= 0) return emptyList()
        val tomorrow =
            record.plan.goal
                ?.let { it.night(today - it.day + 2) }
                .orEmpty()
                .map { it.id }
        val at = pool.indexOfFirst { it.id >= record.sweep }.coerceAtLeast(0)
        val ordered = pool.filter { it.id in tomorrow } + (pool.drop(at) + pool.take(at)).filter { it.id !in tomorrow }
        val week = (pool.sumOf { it.lines } + DAYS_IN_WEEK - 1) / DAYS_IN_WEEK
        return ordered
            .filter { it.id !in taken }
            .upTo(minOf(lines, maxOf(week, PAGE_LINES)))
            .map {
                val last = it.state.last
                if (last == null) {
                    it.item(HifzPart.ROUND, HifzReason.UNTESTED)
                } else {
                    it.item(HifzPart.ROUND, HifzReason.IDLE, today - last)
                }
            }
    }

    /** From the front while they fit in [lines]; the first always does, or a long unit would never come. */
    private fun List<HifzUnit>.upTo(lines: Int): List<HifzUnit> {
        if (lines <= 0) return emptyList()
        var used = 0
        return takeWhile { unit ->
            val fits = used == 0 || used + unit.lines <= lines
            used += unit.lines
            fits
        }.onEach { taken += it.id }
    }

    private fun HifzUnit.overdue(gap: Int): Double =
        state.last?.let { (today - it).toDouble() / gap } ?: Double.MAX_VALUE
}

private val HifzUnit.nearness: Int
    get() = state.run { if (strength == HifzStrength.UNTESTED) claim ?: strength else strength }.ordinal

private fun HifzUnit.item(
    part: HifzPart,
    reason: HifzReason,
    count: Int = 0,
) = HifzItem(id, from, to, part, reason, count)

/** What was memorized lately and is due again, the most overdue first. */
internal fun HifzRecord.recentDue(today: Int): List<HifzUnit> =
    units
        .mapNotNull { unit ->
            val state = unit.state
            val gap = RecentGaps.getOrNull(state.step) ?: return@mapNotNull null
            val waited = today - (state.last ?: return@mapNotNull unit to Double.MAX_VALUE)
            if (waited >= gap) unit to waited.toDouble() / gap else null
        }.sortedByDescending { it.second }
        .map { it.first }

/** The next ayahs to memorize: as many as fill [HifzPlan.newLines], and none while the reader has put it off. */
internal fun HifzRecord.lesson(today: Int): List<HifzItem> {
    if (plan.newLines <= 0 || (plan.newFrom ?: today) > today) return emptyList()
    var left = plan.newLines
    // A line or two left over, of the lesson or of the page, is not worth a lesson of its own.
    val items = mutableListOf<HifzItem>()
    for (gap in gaps()) {
        val (unit, ayahs) = gap
        val reached = minOf(unit.reaching(ayahs.first, left), ayahs.last)
        val short = reached < ayahs.last && unit.lines(reached + 1, ayahs.last) < SMALLEST_LESSON
        val to = if (short) ayahs.last else reached
        val lines = unit.lines(ayahs.first, to)
        items += HifzItem(unit.id, ayahs.first, to, HifzPart.NEW, HifzReason.LESSON, lines)
        left -= lines
        if (left < SMALLEST_LESSON) break
    }
    return items
}

/** The stretches not memorized yet, in the order the reader memorizes them. */
private fun HifzRecord.gaps(): Sequence<Pair<MushafUnit, IntRange>> {
    val known = units.associateBy { it.id }
    val goal = plan.goal
    val order =
        if (plan.order == HifzOrder.BACKWARD) {
            MushafUnits.all
                .groupBy { it.surah }
                .values
                .reversed()
                .flatten()
        } else {
            val (before, after) = MushafUnits.all.partition { it.page < plan.start }
            after + before
        }
    val (first, rest) = order.partition { goal != null && it.page in goal.firstPage..goal.lastPage }
    return (first + rest).asSequence().mapNotNull { unit ->
        val part = known[unit.id]
        when {
            part == null -> unit to unit.ayahs
            part.from > unit.firstAyah -> Pair(unit, unit.firstAyah until part.from)
            part.to < unit.lastAyah -> Pair(unit, part.to + 1..unit.lastAyah)
            else -> null
        }
    }
}

internal const val LIGHT_MINUTES = 5
private const val SECONDS_IN_MINUTE = 60
private const val SMALLEST_LESSON = 3
private const val RECENT_SHARE = 0.4
private const val WEAK_SHARE = 0.2
private const val RESTORE_SHARE = 0.6
