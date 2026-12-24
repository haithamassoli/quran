package com.haithamassoli.aywabayan.core.hifz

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
