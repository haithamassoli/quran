package com.haithamassoli.aywabayan.core.progress

import com.haithamassoli.aywabayan.core.hifz.HifzGoalView
import com.haithamassoli.aywabayan.core.hifz.HifzPlace
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzSpot
import com.haithamassoli.aywabayan.core.hifz.HifzTargetView
import com.haithamassoli.aywabayan.core.hifz.HifzUnit
import com.haithamassoli.aywabayan.core.hifz.hifzView
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.core.hifz.pagesOf
import com.haithamassoli.aywabayan.core.hifz.places
import com.haithamassoli.aywabayan.core.hifz.share
import com.haithamassoli.aywabayan.core.hifz.state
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
    /** `null` for who memorizes nothing. */
    val hifz: ReportHifz?,
    /** The days of a week with something on them. A longer span has none: they would not fit on the page. */
    val days: List<ActiveDay>,
)

@Serializable
data class ReportHifz(
    /** Pages memorized in all; `null` when the reader hides the counts, as every number of the memorization then is. */
    val known: Int?,
    /** Pages memorized in the span. */
    val learned: Int?,
    /** Where they are, the latest surahs of the mushaf last. */
    val places: List<HifzPlace>,
    /** There are more of [places] than the page has room for. */
    val more: Boolean,
    val goal: HifzGoalView?,
    val target: HifzTargetView?,
    /** Where the reader stumbles most. */
    val spots: List<HifzSpot>,
)

fun progressReport(
    wird: WirdRecord,
    hifz: HifzRecord,
    span: ProgressSpan,
    today: Int,
): ProgressReport {
    val period = period(wird, hifz, span, today)
    val figures = progressFigures(wird, hifz, span, today)
    return ProgressReport(
        from = period.first,
        to = today,
        figures = if (hifz.plan.quiet) figures.copy(recited = null) else figures,
        hifz = if (hifz.started || hifz.units.isNotEmpty()) hifz.report(period, today) else null,
        days = if (span == ProgressSpan.WEEK) activeDays(wird, hifz, 1, today).filter { it.level > 0 } else emptyList(),
    )
}

private fun HifzRecord.report(
    period: IntRange,
    today: Int,
): ReportHifz {
    val view = hifzView(on(today), today)
    val learned = units.filter { it.state.since in period }
    val places = learned.places()
    // A unit begun before the span and gone on with in it counts for what was added.
    val pages = pagesOf(learned.sumOf { it.share - (it.before?.takeIf { old -> old.isBefore(period) }?.share ?: 0.0) })
    val quiet = plan.quiet
    return ReportHifz(
        known = view.totals.known.takeUnless { quiet },
        learned = pages.takeUnless { quiet },
        places = places.take(SHOWN_PLACES),
        more = places.size > SHOWN_PLACES,
        goal = view.goal,
        target = view.target,
        spots = view.spots.take(SHOWN_REPORT_SPOTS),
    )
}

private fun HifzUnit.isBefore(period: IntRange) = (state.since ?: period.first) < period.first

private operator fun IntRange.contains(day: Int?): Boolean = day != null && day in this

private const val SHOWN_PLACES = 6
private const val SHOWN_REPORT_SPOTS = 5
