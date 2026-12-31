package com.haithamassoli.aywabayan.core.hifz

import com.haithamassoli.aywabayan.core.wird.weekdayOf
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

private const val TODAY = 20_807
private const val CASES = 120

/** As worked out before the forecast kept count. */
private const val WHOLE_END = 23_120
private const val WHOLE_LINES = 11

/**
 * The forecast of a goal looks through thousands of days and keeps count on the way. Here every day has its lesson
 * worked out from the whole record, as it will be when the day comes: slow, and what the forecast has to agree with.
 */
class HifzForecastTest {
    @Test
    fun theForecastIsWhatTheLessonsOfTheDaysComeTo() {
        val seen = mutableSetOf<String>()
        repeat(CASES) { seed ->
            val random = Random(seed)
            val record = random.reader()
            // The clock can have been put back since the portion was made.
            val today = if (seed % 6 == 0) TODAY - 3 else TODAY
            val plan = record.plan
            val of = plan.aimedUnits()
            val by = plan.goal?.let { it.day - 1 } ?: plan.target?.by
            val end = record.endOf(today, of, plan.newLines, farthest(today, by))
            assertEquals(end, record.lastLesson(today, of, until = farthest(today, by)), "end of $seed")
            if (by != null) {
                val lines = (maxOf(plan.newLines + 1, SMALLEST_LESSON)..MOST_NEW_LINES)
                val least = lines.takeIf { by >= today }?.firstOrNull { record.endOf(today, of, it, by) != null }
                assertEquals(least, record.raised(today, by, of)?.newLines, "raise of $seed")
                seen += if (least == null) "too near" else "raised"
            }
            seen += if (end == null) "no end" else "ends"
        }
        assertEquals(setOf("ends", "no end", "raised", "too near"), seen)
    }

    @Test
    fun aWholeQuranHasTheEndItAlwaysHad() {
        val whole = HifzTarget(HifzScope(juzs = (1..MushafUnits.JUZS).toList()), TODAY + 3 * 365)
        val plan = HifzPlan(weekdays = setOf(0, 1, 2, 3, 4)).aimedAt(whole, lines = 5)
        val aim = assertNotNull(HifzRecord().aim(plan, TODAY).target)
        assertEquals(WHOLE_END to WHOLE_LINES, aim.end to aim.raise?.newLines)
        assertEquals(WHOLE_LINES, HifzRecord().inTime(plan, TODAY)?.newLines)
    }
}

private fun HifzPlan.aimedUnits(): Set<Int> =
    goal?.let { goal -> MushafUnits.all.filter { it.page in goal.firstPage..goal.lastPage }.ids }
        ?: target!!.scope.resolved().ids

/** A record of any kind: none of it, some or nearly all memorized, units in part, a lesson of today begun. */
private fun Random.reader(): HifzRecord {
    val share = listOf(0, 40, 97).random(this)
    val known =
        MushafUnits.all.filter { nextInt(100) < share }.map {
            val from = if (nextBoolean()) it.firstAyah else it.ayahs.random(this)
            HifzKnown(it.id, from = from, to = if (nextBoolean()) it.lastAyah else (from..it.lastAyah).random(this))
        }
    val record = HifzRecord().after(HifzCommand.Begin(plan(), known), TODAY)
    val lesson =
        record.day
            ?.items
            .orEmpty()
            .filter { it.part == HifzPart.NEW }
    val recited =
        lesson.take(nextInt(3)).mapIndexed { index, item ->
            HifzRecitation(item.unit, index + 1L, HifzStrength.STRONG, from = item.from, to = item.to)
        }
    return record.after(HifzCommand.Recite(recited), TODAY)
}

private fun Random.plan(): HifzPlan {
    val plan =
        HifzPlan(
            // None at all, too: such a plan has a lesson on no day.
            weekdays =
                (0 until DAYS_IN_WEEK)
                    .filter { nextInt(3) > 0 }
                    .toSet()
                    .takeIf { nextInt(10) > 0 }
                    .orEmpty(),
            newLines = nextInt(0, 20),
            order = HifzOrder.entries.random(this),
            start = nextInt(1, 605),
            paused = nextInt(15) == 0,
            newFrom = (TODAY + nextInt(-5, 30)).takeIf { nextInt(4) == 0 },
        )
    val by = TODAY + nextInt(-5, 90)
    val page = nextInt(1, 590)
    if (nextInt(3) == 0) {
        return plan.copy(goal = HifzGoal(HifzGoalKind.entries.random(this), by, page, page + nextInt(15)))
    }
    val scope =
        when (nextInt(3)) {
            0 -> HifzScope(surahs = listOf(nextInt(50, 115)))
            1 -> HifzScope(juzs = listOf(nextInt(1, 31)))
            else -> HifzScope(pages = listOf(HifzPages(page, page + nextInt(15))))
        }
    return plan.copy(target = HifzTarget(scope, by.takeIf { nextInt(3) > 0 }))
}

/** The day on which the last of the units [of] is whole, going from day to day with the record each of them finds. */
private fun HifzRecord.endOf(
    today: Int,
    of: Set<Int>,
    lines: Int,
    until: Int,
): Int? {
    val days = if (lines <= 0 || plan.paused) IntRange.EMPTY else maxOf(today, plan.newFrom ?: today)..until
    val then = copy(plan = plan.copy(newLines = lines))
    val known = units.associateTo(mutableMapOf()) { it.id to it.from..it.to }
    return days.firstOrNull { day ->
        val begun = this.day?.takeIf { it.day == day && day == today }
        val rests = begun?.let { it.mode != HifzDayMode.NORMAL } ?: (weekdayOf(day) !in plan.weekdays)
        if (rests) return@firstOrNull false
        val learned = begun?.items.orEmpty().sumOf { if (it.part == HifzPart.NEW && it.done) it.lines else 0 }
        val units = known.map { (id, ayahs) -> HifzUnit(id, ayahs.first, ayahs.last) }
        for (item in then.copy(units = units).lesson(day, lines - learned)) {
            val part = known[item.unit] ?: item.from..item.to
            known[item.unit] = minOf(part.first, item.from)..maxOf(part.last, item.to)
        }
        of.all { known[it] == MushafUnits.all[it].ayahs }
    }
}
