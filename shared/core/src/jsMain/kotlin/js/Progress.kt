@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.progress.ActiveDay
import com.haithamassoli.aywabayan.core.progress.Milestone
import com.haithamassoli.aywabayan.core.progress.ProgressFigures
import com.haithamassoli.aywabayan.core.progress.ProgressReport
import com.haithamassoli.aywabayan.core.progress.ProgressSpan
import com.haithamassoli.aywabayan.core.progress.activeDays
import com.haithamassoli.aywabayan.core.progress.hasProgress
import com.haithamassoli.aywabayan.core.progress.milestones
import com.haithamassoli.aywabayan.core.progress.progressFigures
import com.haithamassoli.aywabayan.core.progress.progressReport
import kotlinx.serialization.builtins.ListSerializer

// «تقدّمي», from the records of the daily portions and of the memorization together.

/** Whether there is anything to show yet. */
@JsExport
fun progressBegun(
    wird: WirdBook,
    hifz: HifzBook,
): Boolean = hasProgress(wird.record, hifz.record)

/** The `ProgressFigures` of a [span], a `ProgressSpan`. */
@JsExport
fun progressFiguresOf(
    wird: WirdBook,
    hifz: HifzBook,
    span: String,
    today: Int,
): String {
    val figures = progressFigures(wird.record, hifz.record, ProgressSpan.valueOf(span.uppercase()), today)
    return json.encodeToString(ProgressFigures.serializer(), figures)
}

/** `ActiveDay[]`: the days of so many weeks, from a Saturday up to [today]. */
@JsExport
fun progressDays(
    wird: WirdBook,
    hifz: HifzBook,
    weeks: Int,
    today: Int,
): String =
    json.encodeToString(ListSerializer(ActiveDay.serializer()), activeDays(wird.record, hifz.record, weeks, today))

/** `Milestone[]`, the latest first. */
@JsExport
fun progressMilestones(
    wird: WirdBook,
    hifz: HifzBook,
): String = json.encodeToString(ListSerializer(Milestone.serializer()), milestones(wird.record, hifz.record))

/** The `ProgressReport` of a [span], a `ProgressSpan`. */
@JsExport
fun progressReportOf(
    wird: WirdBook,
    hifz: HifzBook,
    span: String,
    today: Int,
): String {
    val report = progressReport(wird.record, hifz.record, ProgressSpan.valueOf(span.uppercase()), today)
    return json.encodeToString(ProgressReport.serializer(), report)
}
