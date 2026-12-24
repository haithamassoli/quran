package com.haithamassoli.aywabayan.core.hifz

/** Days a round of everything takes, at the share of the time the round gets. */
internal fun HifzRecord.roundDays(today: Int): Int {
    val lines = units.sumOf { it.lines }
    if (plan.cycle != null || lines == 0) return plan.cycle ?: 0
    val aWeek = linesIn(plan.minutes) * ROUND_SHARE * plan.weekdays.size.coerceAtLeast(1) / DAYS_IN_WEEK
    // The round does not go over a short memorization more than once a week.
    return maxOf((lines / (aWeek * kept(today))).toInt(), minOf(DAYS_IN_WEEK, lines / PAGE_LINES + 1))
}

/** The share of the planned days the reader keeps, over the last month; a new plan is trusted. */
private fun HifzRecord.kept(today: Int): Double {
    val first = active.firstOrNull() ?: today
    val window = minOf(ACTIVE_WINDOW, today - first + 1)
    if (window < DAYS_IN_WEEK) return 1.0
    val planned =
        window *
            plan.weekdays.size
                .coerceAtLeast(1)
                .toDouble() / DAYS_IN_WEEK
    return (active.count { it > today - window } / planned).coerceIn(LEAST_KEPT, 1.0)
}

internal fun HifzRecord.advice(
    today: Int,
    states: Map<Int, HifzState>,
): HifzAdvice? {
    val memorizing = plan.newLines > 0 && !plan.paused && (plan.newFrom ?: today) <= today
    if (!memorizing || (plan.adviceFrom ?: today) > today || units.isEmpty()) return null
    val weak = units.filter { states.getValue(it.id).weak > 0 }.sumOf { it.lines }
    val lines = units.sumOf { it.lines }
    val behind = recentDue(today).sumOf { it.lines }
    val round = roundDays(today)
    val minutes = (plan.minutes * round + LONGEST_ROUND - 1) / LONGEST_ROUND
    return when {
        plan.cycle == null && round > LONGEST_ROUND -> HifzAdvice(HifzAdviceKind.ROUND, minutes)
        lines >= FEW_LINES && weak > lines * MANY_WEAK -> HifzAdvice(HifzAdviceKind.WEAK, plan.minutes)
        behind > linesIn(plan.minutes) -> HifzAdvice(HifzAdviceKind.RECENT, minutesFor(behind))
        else -> null
    }
}

private const val ROUND_SHARE = 0.7
private const val LEAST_KEPT = 0.3
private const val LONGEST_ROUND = 45
private const val FEW_LINES = 75
private const val MANY_WEAK = 0.2
