package com.haithamassoli.aywabayan.core.hifz

import com.haithamassoli.aywabayan.core.util.ceilDiv
import kotlin.math.ceil

/** The whole view on [today]. Call it on a record that is [on] that day. */
fun hifzView(
    record: HifzRecord,
    today: Int,
): HifzView {
    val states = record.units.associate { it.id to it.state }
    val round = record.roundDays(today)
    val lastDay = record.active.lastOrNull()
    return HifzView(
        started = record.started,
        today = record.todayView(today),
        totals = record.units.totals(states, MushafUnits.totalLines).copy(roundDays = round),
        pages = record.map(states, today),
        juzs = record.juzs(states),
        spots = record.spots(),
        advice = record.advice(today, states),
        away = lastDay?.let { today - it }?.takeIf { it >= LONG_AWAY },
        goal = record.goalView(today),
        activeDays = record.active.count { it in today - ACTIVE_WINDOW + 1..today },
        juzToTest = record.juzToTest(),
    )
}

private fun HifzRecord.todayView(today: Int): HifzToday {
    val portion = day?.takeIf { it.day == today }
    val items = portion?.items.orEmpty()
    val left = items.filter { !it.done && it.part != HifzPart.NEW }.sumOf { it.lines }
    return HifzToday(
        mode = portion?.mode ?: HifzDayMode.NORMAL,
        paused = plan.paused,
        done = items.count { it.done },
        total = items.size,
        minutes = if (left == 0) 0 else minutesFor(left),
        runs = items.runs(),
    )
}

/** Night, recent, weak, round, new; within a part in the order of the Quran, joined while they follow each other. */
internal fun List<HifzItem>.runs(): List<HifzRun> =
    sortedWith(compareBy({ it.part }, { it.done }, { it.unit }))
        .fold(mutableListOf<MutableList<HifzItem>>()) { runs, item ->
            val run = runs.lastOrNull()
            if (run != null && run.last().leadsTo(item)) run += item else runs += mutableListOf(item)
            runs
        }.map { items ->
            val first = MushafUnits.all[items.first().unit]
            val last = MushafUnits.all[items.last().unit]
            HifzRun(
                part = items.first().part,
                reason = items.first().reason,
                count = items.maxOf { it.count },
                surah = first.surah,
                firstPage = first.page,
                lastPage = last.page,
                firstAyah = items.first().from,
                lastAyah = items.last().to,
                done = items.all { it.done },
                items = items,
            )
        }

private fun HifzItem.leadsTo(next: HifzItem): Boolean =
    part == next.part && reason == next.reason && done == next.done && unit + 1 == next.unit &&
        // Repairs and lessons are recited one at a time.
        (part == HifzPart.ROUND || part == HifzPart.NIGHT) &&
        MushafUnits.all[unit].surah == MushafUnits.all[next.unit].surah

private fun List<HifzUnit>.totals(
    states: Map<Int, HifzState>,
    whole: Int,
): HifzTotals {
    val byStrength = groupBy { states.getValue(it.id).strength }

    fun pages(strength: HifzStrength) = pagesOf(byStrength[strength].orEmpty().sumOf { it.share })
    return HifzTotals(
        known = pagesOf(sumOf { it.share }),
        strong = pages(HifzStrength.STRONG),
        fair = pages(HifzStrength.FAIR),
        weak = pages(HifzStrength.WEAK),
        lost = pages(HifzStrength.LOST),
        untested = pages(HifzStrength.UNTESTED),
        share = sumOf { it.lines } * THOUSAND / whole.coerceAtLeast(1),
    )
}

/**
 * How much of its page a unit is. Not its lines out of fifteen: the headings of the surahs are no lines of text, and the
 * whole mushaf would come out fifteen pages short.
 */
private val HifzUnit.share: Double get() = lines.toDouble() / MushafUnits.linesOnPage(mushaf.page)

/** Any part of a page counts for one. The shares of a whole page do not add up to exactly one. */
private fun pagesOf(shares: Double) = ceil(shares - ROUNDING).toInt()

private fun HifzRecord.map(
    states: Map<Int, HifzState>,
    today: Int,
): List<Int> {
    val pages = MutableList(MushafUnits.all.last().page) { HifzPage.UNKNOWN }
    // A page is as firm as the least firm of its surahs.
    for (unit in units) {
        val state = states.getValue(unit.id)
        val waited = state.last?.let { today - it } ?: Int.MAX_VALUE
        val age =
            when {
                waited <= LATELY -> 0
                waited <= SOME_WEEKS -> 1
                else -> 2
            }
        val at = unit.mushaf.page - 1
        val code = HifzPage.code(state.strength, age)
        if (pages[at] == HifzPage.UNKNOWN || code < pages[at]) pages[at] = code
    }
    return pages
}

private fun HifzRecord.juzs(states: Map<Int, HifzState>): List<HifzTotals> {
    val known = units.associateBy { it.id }
    return (1..MushafUnits.JUZS).map { juz ->
        val all = MushafUnits.ofJuz(juz)
        all.mapNotNull { known[it.id] }.totals(states, all.sumOf { it.lines() })
    }
}

/** From the results the units still keep, so an ayah recited well since leaves the list with them. */
private fun HifzRecord.spots(): List<HifzSpot> =
    units
        .flatMap { unit ->
            unit.results
                .flatMap { result -> result.ayahs.distinct().map { it to result.day } }
                .groupBy({ it.first }, { it.second })
                .map { (ayah, days) -> HifzSpot(unit.mushaf.surah, ayah, days.size, days.max()) }
        }.sortedWith(compareByDescending<HifzSpot> { it.times }.thenByDescending { it.last })
        .take(SHOWN_SPOTS)

private fun HifzRecord.goalView(today: Int): HifzGoalView? {
    val goal = plan.goal?.takeIf { today <= it.lastDay } ?: return null
    val known = units.associateBy { it.id }
    val all = (goal.firstPage..goal.lastPage).flatMap(MushafUnits::ofPage)
    val left = all.sumOf { it.lines() } - all.sumOf { known[it.id]?.lines ?: 0 }
    val days = goal.day - today
    val aDay = ceilDiv(left, days.coerceAtLeast(1))
    return HifzGoalView(
        goal = goal,
        daysLeft = days,
        pagesLeft = pagesOf(goal.lastPage - goal.firstPage + 1 - all.sumOf { known[it.id]?.share ?: 0.0 }),
        linesADay = aDay,
        onTime = aDay == 0 || aDay <= plan.newLines * plan.weekdays.size / DAYS_IN_WEEK,
        tonight = goal.night(1 - days).map { it.page }.distinct(),
    )
}

private fun HifzRecord.juzToTest(): Int? {
    val known =
        units
            .filter {
                it.from == it.mushaf.firstAyah && it.to == it.mushaf.lastAyah
            }.mapTo(mutableSetOf()) { it.id }
    val tested =
        tests
            .filter { it.kind == HifzTestKind.JUZ || it.kind == HifzTestKind.EXAM || it.kind == HifzTestKind.PLACEMENT }
            .filter { it.surah == null }
            .map { it.firstPage..it.lastPage }
    // Only what was memorized with the app: a reader who came with twenty ajza' is not sent twenty tests.
    return (1..MushafUnits.JUZS).firstOrNull { juz ->
        val pages = MushafUnits.pagesOfJuz(juz)
        val all = MushafUnits.ofJuz(juz)
        all.all { it.id in known } && units.any { it.state.since != null && it.mushaf.page in pages } &&
            tested.none { it.first <= pages.first && it.last >= pages.last }
    }
}

private const val LONG_AWAY = 30
private const val ROUNDING = 1e-6
internal const val ACTIVE_WINDOW = 30
private const val LATELY = 14
private const val SOME_WEEKS = 45
private const val SHOWN_SPOTS = 10
private const val THOUSAND = 1000
