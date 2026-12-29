package com.haithamassoli.aywabayan.core.sync

import com.haithamassoli.aywabayan.core.hifz.HifzDay
import com.haithamassoli.aywabayan.core.hifz.HifzItem
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzUnit
import com.haithamassoli.aywabayan.core.hifz.KEPT_RESULTS
import com.haithamassoli.aywabayan.core.hifz.lessons
import com.haithamassoli.aywabayan.core.hifz.with
import kotlinx.serialization.json.JsonObject

// What is left of the memorization when two devices changed it (SyncMerges.kt has the rule).

/** Each option on its own: another device may have changed the minutes while this one learned the reader's pace. */
internal fun SyncKind.Both<HifzPlanRow>.mergedPlan(): HifzPlanRow {
    val started = local.started || remote.started
    val base = base
    // A plan the reader never made does not stand against one they did.
    if (base == null) return (if (remote.started || !local.started) remote else local).copy(started = started)
    val serializer = HifzPlan.serializer()

    fun fields(plan: HifzPlan) = syncJson.encodeToJsonElement(serializer, plan) as JsonObject
    val before = fields(base.plan)
    val mine = fields(local.plan)
    val theirs = fields(remote.plan)
    val fields =
        (mine.keys + theirs.keys).mapNotNull { name ->
            // Absent is the default, which is a choice like another.
            val value = if (mine[name] == before[name]) theirs[name] else mine[name]
            value?.let { name to it }
        }
    val plan = syncJson.decodeFromJsonElement(serializer, JsonObject(fields.toMap()))
    // A goal set on one device and a target on the other: one of them can stay, and it is the one set here.
    val both = plan.goal != null && plan.target != null
    val here = mine["target"] != before["target"]
    val one = if (both) plan.copy(goal = plan.goal.takeUnless { here }, target = plan.target.takeIf { here }) else plan
    return HifzPlanRow(one, started)
}

/** Today's portion, recited here and there: what is done on either is done. */
internal fun SyncKind.Both<HifzDayRow>.mergedHifzDay(): HifzDayRow {
    val mine = local.day
    val theirs = remote.day
    return when {
        mine == null || theirs == null -> if (mine != null) local else remote

        mine.day != theirs.day -> if (mine.day > theirs.day) local else remote

        // The portion the reader chose by hand, else the one further on.
        mine.chosen != theirs.chosen -> if (mine.chosen) local.with(theirs) else remote.with(mine)

        else -> if (mine.done().size > theirs.done().size) local.with(theirs) else remote.with(mine)
    }
}

private fun HifzDay.done(): Map<List<Int>, HifzItem> =
    items.filter { it.done }.associateBy { listOf(it.unit, it.from, it.to) }

/** With what is done in [other] done here too. */
private fun HifzDayRow.with(other: HifzDay): HifzDayRow {
    val left = other.done().toMutableMap()
    val day = day ?: return this
    val items = day.items.map { if (left.remove(listOf(it.unit, it.from, it.to)) != null) it.copy(done = true) else it }
    return copy(day = day.copy(items = items + left.values))
}

/** Every recitation of either, worked out in the order they happened. */
internal fun SyncKind.Both<HifzUnit>.mergedUnit(): HifzUnit {
    fun recited(unit: HifzUnit) = unit.results.lastOrNull()?.at ?: 0
    val later =
        compareValuesBy(local, remote, ::recited, { it.base.last ?: 0 }, { it.to - it.from }) > 0
    val (main, other) = if (later) local to remote else remote to local
    // The oldest are in the base once there are too many, and a lesson that added to the unit began it again.
    val since = if (main.results.size >= KEPT_RESULTS || main.before != null) main.results.first().at else 0
    val known = main.results.mapTo(mutableSetOf()) { it.at }
    val all = other.results.filter { it.at > since && it.at !in known }.fold(main, HifzUnit::with)
    val touching = other.from <= main.to + 1 && main.from <= other.to + 1
    if (!touching) return all
    val learned = (main.lessons + other.lessons).distinct().sortedWith(compareBy({ it.day }, { it.from }, { it.to }))
    return all.copy(from = minOf(main.from, other.from), to = maxOf(main.to, other.to), learned = learned)
}
