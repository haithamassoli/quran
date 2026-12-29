package com.haithamassoli.aywabayan.core.hifz

import com.haithamassoli.aywabayan.core.util.ceilDiv

// Where the reader stands on the way to an exam, to the taraweeh, or to what they set out to memorize.

internal fun HifzRecord.goalView(today: Int): HifzGoalView? {
    val goal = plan.goal?.takeIf { today <= it.lastDay } ?: return null
    val known = units.associateBy { it.id }
    val all = (goal.firstPage..goal.lastPage).flatMap(MushafUnits::ofPage)
    val left = all.sumOf { it.lines() } - all.sumOf { known[it.id]?.lines ?: 0 }
    val days = goal.day - today
    val end = lastLesson(today, of = all.ids, until = farthest(today, goal.day))
    // The day itself is for reciting them, not for a lesson.
    val onTime = left == 0 || (end != null && end < goal.day)
    val raise = if (onTime) null else raised(today, goal.day - 1, all.ids)
    return HifzGoalView(
        goal = goal,
        daysLeft = days,
        pagesLeft = pagesOf(goal.lastPage - goal.firstPage + 1 - all.sumOf { known[it.id]?.share ?: 0.0 }),
        linesADay = raise?.newLines ?: ceilDiv(left, days.coerceAtLeast(1)),
        onTime = onTime,
        tonight = goal.night(1 - days).map { it.page }.distinct(),
        raise = raise,
    )
}

internal fun HifzRecord.targetView(today: Int): HifzTargetView? {
    val target = plan.target ?: return null
    val all = target.scope.resolved()
    val known = units.associateBy { it.id }
    val left = all.sumOf { unit -> unit.share - (known[unit.id]?.share ?: 0.0) }
    val memorized = all.all { unit -> known[unit.id]?.run { from == unit.firstAyah && to == unit.lastAyah } == true }
    val end = if (memorized) null else lastLesson(today, of = all.ids, until = farthest(today, target.by))
    val onTime = memorized || target.by == null || (end != null && end <= target.by)
    return HifzTargetView(
        target = target,
        pages = pagesOf(all.sumOf { it.share }),
        pagesLeft = if (memorized) 0 else pagesOf(left).coerceAtLeast(1),
        daysLeft = target.by?.let { it - today },
        end = end,
        onTime = onTime,
        raise = if (onTime) null else raised(today, target.by, all.ids),
        move = if (onTime || end == null) null else plan.copy(target = target.copy(by = end)),
    )
}

internal val List<MushafUnit>.ids: Set<Int> get() = mapTo(mutableSetOf()) { it.id }
