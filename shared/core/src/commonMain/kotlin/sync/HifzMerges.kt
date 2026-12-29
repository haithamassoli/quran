package com.haithamassoli.aywabayan.core.sync

import com.haithamassoli.aywabayan.core.hifz.HifzDay
import com.haithamassoli.aywabayan.core.hifz.HifzItem
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzUnit
import com.haithamassoli.aywabayan.core.hifz.KEPT_RESULTS
import com.haithamassoli.aywabayan.core.hifz.firstTimes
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
    // What is to be memorized and the lines it takes a day are one choice: without lessons nobody comes to its end, and an
    // exam set on one device leaves no room for the target set on the other. It is the one made here.
    val aimed = listOf(mine, theirs).firstOrNull { plan -> AIMS.any { plan[it] != before[it] } }
    val fields =
        (mine.keys + theirs.keys).mapNotNull { name ->
            // Absent is the default, which is a choice like another.
            val value =
                when {
                    aimed != null && name in AIMS + LINES -> aimed[name]
                    mine[name] == before[name] -> theirs[name]
                    else -> mine[name]
                }
            value?.let { name to it }
        }
    return HifzPlanRow(syncJson.decodeFromJsonElement(serializer, JsonObject(fields.toMap())), started)
}

/** The fields of a plan that say what is to be memorized, and those that say how fast. */
private val AIMS = setOf("goal", "target")
private val LINES = setOf("newLines", "newFrom")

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
    val ayahs = minOf(main.from, other.from)..maxOf(main.to, other.to)
    return all.copy(
        from = ayahs.first,
        to = ayahs.last,
        learned = (main.lessons + other.lessons).firstTimes(ayahs),
    )
}
