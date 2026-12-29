package com.haithamassoli.aywabayan.core.hifz

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Setting out to memorize something: what a plan becomes, what the days after it look like, and the targets that are
 * ready to be chosen.
 */

/** This plan with [target], and [lines] to memorize a day. Without one, a reader who only reviews goes back to that. */
fun HifzPlan.aimedAt(
    target: HifzTarget?,
    lines: Int = newLines,
): HifzPlan {
    val amount = if (target == null && path == HifzPath.MAINTAIN) 0 else lines
    // What was put off is wanted again by who sets out for more of it.
    return copy(target = target, goal = goal.takeIf { target == null }, newLines = amount, newFrom = null)
}

/** The plan with as few lines a day as [HifzPlan.target] needs to be memorized in time; `null` when it is too many. */
fun HifzRecord.inTime(
    plan: HifzPlan,
    today: Int,
): HifzPlan? {
    val by = plan.target?.by ?: return null
    val units =
        plan.target.scope
            .resolved()
            .ids
    return after(planning(plan), today).raised(today, by, units, least = SMALLEST_LESSON)
}

/**
 * With today's lesson worked out again when it is not the one the plan has: two devices set out for something apart from
 * each other, and the sync kept the plan of one with the portion of the other. A lesson begun stays, but not for more of
 * what is not the target.
 */
internal fun HifzRecord.withLessonOfPlan(): HifzRecord {
    val lessons = day?.lessons ?: return this
    val again = planned(day.day)
    val of =
        plan.target
            ?.scope
            ?.resolved()
            ?.ids
    val stands =
        if (lessons.any { it.done }) {
            lessons.all { it.done || of == null || it.unit in of }
        } else {
            lessons == again.day?.lessons
        }
    return if (stands) this else again
}

private val HifzDay.lessons get() = items.filter { it.part == HifzPart.NEW }

/** The command that makes [plan] the reader's: the first one for who has none yet. */
fun HifzRecord.planning(plan: HifzPlan): HifzCommand =
    if (started) HifzCommand.Plan(plan) else HifzCommand.Begin(plan, emptyList())

/** A day to come: what is memorized on it, and how much is reviewed. */
@Serializable
data class HifzAhead(
    val day: Int,
    val new: List<HifzPlace>,
    /** Lines of [new]. */
    val lines: Int,
    /** Pages to review. An estimate: it follows from how the days before it go. */
    val review: Int,
)

/**
 * The next [count] days that ask for something, as the record will have them when all of it is recited well: each is
 * worked out by the same rules as today, after the recitations of the days before it.
 */
fun HifzRecord.ahead(
    today: Int,
    count: Int,
): List<HifzAhead> {
    val days = mutableListOf<HifzAhead>()
    var record = this
    var day = today
    while (days.size < count && day < today + FARTHEST_AHEAD) {
        record = record.on(day)
        val left =
            record.day
                ?.items
                .orEmpty()
                .filter { !it.done }
        if (left.isNotEmpty()) {
            days += left.ahead(day)
            record = record.after(HifzCommand.Recite(left.recitedWell(day)), day)
        }
        day++
    }
    return days
}

private fun List<HifzItem>.ahead(day: Int): HifzAhead {
    val (new, review) = partition { it.part == HifzPart.NEW }
    return HifzAhead(
        day,
        new.map { HifzUnit(it.unit, it.from, it.to) }.places(),
        new.sumOf { it.lines },
        pagesOf(review.sumOf { HifzUnit(it.unit, it.from, it.to).share }),
    )
}

private fun List<HifzItem>.recitedWell(day: Int): List<HifzRecitation> {
    // Later than any time the reader's own recitations of the day can have, in whichever time zone.
    val at = (day + 2L) * MILLIS_IN_DAY
    return mapIndexed { index, item ->
        HifzRecitation(item.unit, at + index, HifzStrength.STRONG, from = item.from, to = item.to)
    }
}

/** What a plan comes to, told before it is saved. */
@Serializable
data class HifzAim(
    val target: HifzTargetView?,
    val days: List<HifzAhead>,
)

fun HifzRecord.aim(
    plan: HifzPlan,
    today: Int,
    count: Int = SHOWN_AHEAD,
): HifzAim {
    val then = after(planning(plan), today)
    return HifzAim(hifzView(then, today).target, then.ahead(today, count))
}

/** The targets a reader sets with one choice. They only set what could be set by hand. */
@Serializable
enum class HifzTemplate(
    val scope: HifzScope,
    /** For who memorizes nothing yet; a reader's own amount stays. */
    internal val lines: Int,
) {
    @SerialName("amma")
    AMMA(HifzScope(juzs = listOf(MushafUnits.JUZS)), HALF_PAGE),

    @SerialName("mulk")
    MULK(HifzScope(surahs = listOf(AL_MULK)), SMALLEST_LESSON),

    @SerialName("kahf")
    KAHF(HifzScope(surahs = listOf(AL_KAHF)), HALF_PAGE),

    @SerialName("baqarah")
    BAQARAH(HifzScope(surahs = listOf(AL_BAQARAH)), HALF_PAGE),
}

@Serializable
data class HifzOffer(
    val template: HifzTemplate,
    /** What it makes of the reader's plan. */
    val plan: HifzPlan,
    /** The day it is memorized on. */
    val end: Int?,
    /** The reader has this very target already. */
    val set: Boolean,
    /** It takes the place of another target or goal. */
    val replaces: Boolean,
)

/** The templates in their order, without those the reader has memorized. */
fun HifzRecord.hifzOffers(today: Int): List<HifzOffer> =
    HifzTemplate.entries.mapNotNull { template ->
        val set = plan.target?.scope == template.scope
        val aimed =
            plan.aimedAt(
                HifzTarget(template.scope),
                plan.newLines.takeIf { started && it > 0 } ?: template.lines,
            )
        val view = hifzView(after(planning(aimed.copy(paused = false)), today), today).target
        if (view == null || view.pagesLeft == 0) {
            null
        } else {
            val replaces = !set && (plan.target != null || plan.goal != null)
            HifzOffer(template, aimed.copy(paused = false), view.end, set, replaces)
        }
    }

/** The days a preview has: enough to see how they go on. */
const val SHOWN_AHEAD = 3
private const val FARTHEST_AHEAD = 60
private const val MILLIS_IN_DAY = 86_400_000L
private const val AL_BAQARAH = 2
private const val AL_KAHF = 18
private const val AL_MULK = 67
