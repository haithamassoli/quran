package com.haithamassoli.aywabayan.core.hifz

import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.wird.weekdayOf

/** The next ayahs to memorize: as many as fill [lines], and none while the reader has put it off. */
internal fun HifzRecord.lesson(
    today: Int,
    lines: Int,
): List<HifzItem> {
    if ((plan.newFrom ?: today) > today) return emptyList()
    return lesson(newOrder().gaps(units.associate { it.id to it.from..it.to }), lines, plan.newLines)
}

private fun lesson(
    gaps: Sequence<Pair<MushafUnit, IntRange>>,
    lines: Int,
    planned: Int,
): List<HifzItem> {
    // What is left of a lesson begun can be too little for another; a plan of so few lines is the reader's choice.
    if (lines <= 0 || (lines != planned && lines < SMALLEST_LESSON)) return emptyList()
    var left = lines
    // A line or two left over, of the lesson or of the page, is not worth a lesson of its own.
    val items = mutableListOf<HifzItem>()
    for ((unit, ayahs) in gaps) {
        val reached = minOf(unit.reaching(ayahs.first, left), ayahs.last)
        val short = reached < ayahs.last && unit.lines(reached + 1, ayahs.last) < SMALLEST_LESSON
        val to = if (short) ayahs.last else reached
        val taken = unit.lines(ayahs.first, to)
        items += HifzItem(unit.id, ayahs.first, to, HifzPart.NEW, HifzReason.LESSON, taken)
        left -= taken
        if (left < SMALLEST_LESSON) break
    }
    return items
}

/**
 * The units in the order the reader memorizes them. The pages of a goal come first and the others after them, as an
 * exam is only a day on the way. A target is all there is: who set out to memorize «الملك» is asked what comes next, and
 * not led on to «البقرة».
 */
private fun HifzRecord.newOrder(): List<MushafUnit> {
    val goal = plan.goal
    val target =
        plan.target
            ?.scope
            ?.resolved()
            ?.ids
    val order =
        if (plan.order == HifzOrder.BACKWARD) {
            (TOTAL_SURAHS downTo 1).flatMap(MushafUnits::ofSurah)
        } else {
            val (before, after) = MushafUnits.all.partition { it.page < plan.start }
            after + before
        }
    if (target != null) return order.filter { it.id in target }
    val (first, rest) = order.partition { goal != null && it.page in goal.firstPage..goal.lastPage }
    return first + rest
}

/** The stretches of these units that are not among the [known] ayahs. */
private fun List<MushafUnit>.gaps(known: Map<Int, IntRange>): Sequence<Pair<MushafUnit, IntRange>> =
    asSequence().mapNotNull { unit -> unit.gap(known[unit.id])?.let { unit to it } }

/** The first ayahs of the unit that are not in the [known] part of it; `null` when it is whole. */
private fun MushafUnit.gap(known: IntRange?): IntRange? =
    when {
        known == null -> ayahs
        known.first > firstAyah -> firstAyah until known.first
        known.last < lastAyah -> known.last + 1..lastAyah
        else -> null
    }

/**
 * The day on which the last ayah of the units [of] is memorized with [lines] a day, when every lesson holds. The
 * lessons are those the days will really have: whole ayahs, on the days of the plan, today's as far as it is still to
 * come. `null` when that is no day, or years away.
 */
internal fun HifzRecord.lastLesson(
    today: Int,
    of: Set<Int>,
    lines: Int = plan.newLines,
    until: Int = farthest(today),
): Int? = LessonsToCome(this, today, of).last(lines, until)

/** [lastLesson] for any amount a day: what does not depend on the amount is worked out once, as [raised] tries many. */
private class LessonsToCome(
    record: HifzRecord,
    private val today: Int,
    private val of: Set<Int>,
) {
    private val plan = record.plan
    private val before = record.units.associate { it.id to it.from..it.to }
    private val order = record.newOrder().filter { it.gap(before[it.id]) != null }
    private val learnedToday = record.learnedToday(today)

    fun last(
        lines: Int,
        until: Int,
    ): Int? {
        if (lines <= 0 || plan.paused) return null
        val known = before.toMutableMap()
        // There can be thousands of days, so none of them walks the whole order: it goes on from the first unit that is
        // not whole, and what is left of the units asked about is counted.
        var at = 0
        var left = order.count { it.id in of }
        return (maxOf(today, plan.newFrom ?: today)..until).firstOrNull { day ->
            val learned = learnedOn(day) ?: return@firstOrNull false
            for (item in lesson(order.subList(at, order.size).gaps(known), lines - learned, lines)) {
                val part = known[item.unit]
                val now = minOf(part?.first ?: item.from, item.from)..maxOf(part?.last ?: item.to, item.to)
                known[item.unit] = now
                if (item.unit in of && MushafUnits.all[item.unit].gap(now) == null) left--
            }
            while (at < order.size && order[at].gap(known[order[at].id]) == null) at++
            left == 0
        }
    }

    /** The lines of the lesson of [day] that are memorized already; `null` when it has none. */
    private fun learnedOn(day: Int): Int? =
        when {
            day == today -> learnedToday
            weekdayOf(day) in plan.weekdays -> 0
            else -> null
        }
}

/** How far the days are looked through: years, and as many after the day the reader chose, for one that is late. */
internal fun farthest(
    today: Int,
    by: Int? = null,
): Int = maxOf(today, by ?: today) + FARTHEST_LESSON

/** The lines of today's lesson that are memorized already; `null` when today has none. */
private fun HifzRecord.learnedToday(today: Int): Int? {
    val begun = day?.takeIf { it.day == today }
    val mode = begun?.mode ?: if (weekdayOf(today) in plan.weekdays) HifzDayMode.NORMAL else HifzDayMode.REST
    if (mode != HifzDayMode.NORMAL) return null
    return begun
        ?.items
        .orEmpty()
        .filter { it.part == HifzPart.NEW && it.done }
        .sumOf { it.lines }
}

/** The plan with the fewest lines a day that have the units [of] memorized by the day [by]; `null` when it is too many. */
internal fun HifzRecord.raised(
    today: Int,
    by: Int,
    of: Set<Int>,
    least: Int = plan.newLines + 1,
): HifzPlan? {
    if (by < today) return null
    val lessons = LessonsToCome(this, today, of)
    return (maxOf(least, SMALLEST_LESSON)..MOST_NEW_LINES)
        .firstOrNull { lines -> lessons.last(lines, until = by) != null }
        ?.let { plan.copy(newLines = it) }
}

internal const val SMALLEST_LESSON = 3

/** Two pages a day: more than that is not offered to anyone, though a reader's own plan can hold it. */
const val MOST_NEW_LINES = 2 * PAGE_LINES

private const val FARTHEST_LESSON = 10 * 366
