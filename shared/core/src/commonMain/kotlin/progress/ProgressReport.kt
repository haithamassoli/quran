package com.haithamassoli.aywabayan.core.progress

import com.haithamassoli.aywabayan.core.hifz.HifzGoalView
import com.haithamassoli.aywabayan.core.hifz.HifzPlace
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzSpot
import com.haithamassoli.aywabayan.core.hifz.HifzTargetView
import com.haithamassoli.aywabayan.core.hifz.HifzUnit
import com.haithamassoli.aywabayan.core.hifz.hifzView
import com.haithamassoli.aywabayan.core.hifz.lessons
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.core.hifz.pagesOf
import com.haithamassoli.aywabayan.core.hifz.places
import com.haithamassoli.aywabayan.core.hifz.share
import com.haithamassoli.aywabayan.core.wird.DAYS_IN_WEEK
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import kotlinx.serialization.Serializable

/**
 * One page about the reader for a teacher or a parent. It has what was done and never what was missed: the reader hands
 * it over themselves, and a list of empty days is nothing anyone would hand over. Nobody is named on it, as the app does
 * not know who reads.
 */
@Serializable
data class ProgressReport(
    /** The first day it is about, and the last: today. */
    val from: Int,
    val to: Int,
    val figures: ProgressFigures,
    /** `null` when there is nothing to say of it, a plan just begun included. */
    val hifz: ReportHifz?,
    /** The days of a week that have something to say. A longer span has none: they would not fit on the page. */
    val days: List<ActiveDay>,
)

@Serializable
data class ReportHifz(
    /** Pages memorized in all; `null` when the reader hides the counts, as every number of the memorization then is. */
    val known: Int?,
    /** Something was recited in the span, also when the days of it are not counted for the reader. */
    val recited: Boolean,
    /** Pages memorized in the span. */
    val learned: Int?,
    /** Where they are, the latest surahs of the mushaf last. */
    val places: List<HifzPlace>,
    /** There are more of [places] than the page has room for. */
    val more: Boolean,
    val goal: HifzGoalView?,
    val target: HifzTargetView?,
    /** Where the reader stumbles most, in the order of the mushaf. */
    val spots: List<HifzSpot>,
)

/**
 * The report of the last seven days, thirty, or year, whichever [span] is nearest: not of the week since Saturday, as
 * «تقدّمي» counts, or who hands it over on a Saturday would have a page about one day.
 */
fun progressReport(
    wird: WirdRecord,
    hifz: HifzRecord,
    span: ProgressSpan,
    today: Int,
): ProgressReport {
    val length =
        when (span) {
            ProgressSpan.WEEK -> DAYS_IN_WEEK
            ProgressSpan.MONTH -> DAYS_IN_MONTH
            else -> DAYS_IN_YEAR
        }
    val period = today - length + 1..today
    val figures = figuresIn(period, wird, hifz)
    val shown =
        figures.copy(
            recited = figures.recited.takeUnless { hifz.plan.quiet },
            // Seconds alone are no figure on a page.
            read = (figures.minutes ?: 0) > 0 || (figures.pages ?: 0) > 0,
        )
    return ProgressReport(
        from = period.first,
        to = today,
        figures = shown,
        hifz = hifz.report(period, today, recited = (figures.recited ?: 0) > 0).takeIf { it.says },
        days = if (span == ProgressSpan.WEEK) activeDays(period, wird, hifz).filter { it.says } else emptyList(),
    )
}

/** A surah marked as read elsewhere has neither time nor pages: its row would be empty. */
private val ActiveDay.says get() = minutes > 0 || pages > 0 || recited

/** Whether any line of it would be on the page. */
private val ReportHifz.says
    get() =
        recited || goal != null || target != null || places.isNotEmpty() || spots.isNotEmpty() || (known ?: 0) > 0

private fun HifzRecord.report(
    period: IntRange,
    today: Int,
    recited: Boolean,
): ReportHifz {
    val view = hifzView(on(today), today)
    val learned = units.flatMap { it.learnedIn(period) }
    val places = learned.places()
    val pages = pagesOf(learned.sumOf { it.share })
    val quiet = plan.quiet
    return ReportHifz(
        known = view.totals.known.takeUnless { quiet },
        recited = recited,
        learned = pages.takeUnless { quiet },
        places = places.take(SHOWN_PLACES),
        more = places.size > SHOWN_PLACES,
        goal = view.goal,
        target = view.target,
        spots = view.spots.take(SHOWN_REPORT_SPOTS).sortedWith(compareBy({ it.surah }, { it.ayah })),
    )
}

/** The parts of it that were memorized in the [period], each as a unit of its own. */
private fun HifzUnit.learnedIn(period: IntRange): List<HifzUnit> {
    val then = lessons.filter { it.day in period }
    return (from..to)
        .filter { ayah -> then.any { ayah in it.from..it.to } }
        .fold(emptyList()) { parts, ayah ->
            val last = parts.lastOrNull()?.takeIf { it.to == ayah - 1 }
            if (last == null) parts + HifzUnit(id, ayah, ayah) else parts.dropLast(1) + last.copy(to = ayah)
        }
}

private const val SHOWN_PLACES = 6
private const val SHOWN_REPORT_SPOTS = 5
private const val DAYS_IN_MONTH = 30
private const val DAYS_IN_YEAR = 365
