package com.haithamassoli.aywabayan.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.progress.ProgressFigures
import com.haithamassoli.aywabayan.core.progress.ProgressReport
import com.haithamassoli.aywabayan.core.progress.ReportHifz
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.hifz.DayFormsSubject
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.hifz.surahName
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.progress_report_app
import com.haithamassoli.aywabayan.ui.resources.progress_report_ayah
import com.haithamassoli.aywabayan.ui.resources.progress_report_done
import com.haithamassoli.aywabayan.ui.resources.progress_report_goal
import com.haithamassoli.aywabayan.ui.resources.progress_report_heading
import com.haithamassoli.aywabayan.ui.resources.progress_report_heard
import com.haithamassoli.aywabayan.ui.resources.progress_report_hifz
import com.haithamassoli.aywabayan.ui.resources.progress_report_known
import com.haithamassoli.aywabayan.ui.resources.progress_report_learned
import com.haithamassoli.aywabayan.ui.resources.progress_report_more
import com.haithamassoli.aywabayan.ui.resources.progress_report_name
import com.haithamassoli.aywabayan.ui.resources.progress_report_notes
import com.haithamassoli.aywabayan.ui.resources.progress_report_pages
import com.haithamassoli.aywabayan.ui.resources.progress_report_period
import com.haithamassoli.aywabayan.ui.resources.progress_report_places
import com.haithamassoli.aywabayan.ui.resources.progress_report_reading
import com.haithamassoli.aywabayan.ui.resources.progress_report_recited
import com.haithamassoli.aywabayan.ui.resources.progress_report_spots
import com.haithamassoli.aywabayan.ui.resources.progress_report_teacher
import com.haithamassoli.aywabayan.ui.resources.progress_report_time
import com.haithamassoli.aywabayan.ui.wird.timeText
import org.jetbrains.compose.resources.stringResource

/**
 * The page itself, A4 and always dark on white: it is made to be printed, whatever the colours of the app are. The
 * name, the teacher and the notes are lines to write on, as the app knows none of them.
 */
@Composable
internal fun ReportPage(
    report: ProgressReport,
    modifier: Modifier = Modifier,
) {
    CompositionLocalProvider(LocalTextStyle provides pageStyle()) {
        Column(
            modifier.fillMaxSize().background(Color.White).padding(horizontal = 42.dp, vertical = 40.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Head(report)
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Blank(Res.string.progress_report_name, Modifier.weight(1f))
                Blank(Res.string.progress_report_teacher, Modifier.weight(1f))
            }
            report.hifz?.let { Hifz(it, report) }
            Reading(report.figures)
            if (report.days.isNotEmpty()) ReportDays(report)
            Spacer(Modifier.weight(1f))
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Blank(Res.string.progress_report_notes, Modifier.fillMaxWidth())
                Rule(Ink.line)
            }
        }
    }
}

/** Whether there is nothing at all to put on the page. */
internal val ProgressReport.empty: Boolean
    get() =
        hifz == null && !figures.read && figures.done == 0

@Composable
private fun Head(report: ProgressReport) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Words(
                    stringResource(Res.string.progress_report_heading),
                    Modifier.semantics { heading() },
                    22.sp,
                    weight = FontWeight.Bold,
                )
                val from = dateText(report.from, report.to)
                Words(stringResource(Res.string.progress_report_period, from, yearText(report.to)), color = Ink.quiet)
            }
            Words(stringResource(Res.string.progress_report_app), color = Ink.accent, weight = FontWeight.Bold)
        }
        Rule(Ink.accent, thick = true)
    }
}

/** With its year whichever it is: a paper is found again years later. */
@Composable
private fun yearText(day: Int): String = dateText(day, today = 0)

@Composable
private fun Hifz(
    hifz: ReportHifz,
    report: ProgressReport,
) = Part(Res.string.progress_report_hifz) {
    Figures(
        listOfNotNull(
            hifz.known
                ?.takeIf { it > 0 }
                ?.let { Res.string.progress_report_known to counted(it, PageForms) },
            hifz.learned
                ?.takeIf { it > 0 }
                ?.let { Res.string.progress_report_learned to counted(it, PageForms) },
            report.figures.recited
                ?.takeIf { it > 0 }
                ?.let { Res.string.progress_report_recited to counted(it, DayFormsSubject) },
        ),
    )
    if (hifz.recited && report.figures.recited == null) Words(stringResource(Res.string.progress_report_heard))
    if (hifz.places.isNotEmpty()) {
        val places = hifz.places.map { it.text() }.joinToString("، ")
        Line(
            Res.string.progress_report_places,
            if (hifz.more) stringResource(Res.string.progress_report_more, places) else places,
        )
    }
    val counts = hifz.known != null
    val goal = hifz.target?.text(report.to, counts) ?: hifz.goal?.text(report.to)
    if (goal != null) Line(Res.string.progress_report_goal, goal)
    if (hifz.spots.isNotEmpty()) {
        val spots =
            hifz.spots.map {
                stringResource(Res.string.progress_report_ayah, surahName(it.surah), it.ayah.toArabicIndicDigits())
            }
        Line(Res.string.progress_report_spots, spots.joinToString("، "))
    }
}

@Composable
private fun Reading(figures: ProgressFigures) {
    val shown =
        listOfNotNull(
            figures.pages?.takeIf { it > 0 }?.let { Res.string.progress_report_pages to counted(it, PageForms) },
            figures.minutes?.takeIf { it > 0 }?.let { Res.string.progress_report_time to timeText(it) },
            // Of how many is left out: it would count the days that were missed.
            figures.done.takeIf { it > 0 }?.let { Res.string.progress_report_done to counted(it, DayFormsSubject) },
        )
    if (shown.isNotEmpty()) Part(Res.string.progress_report_reading) { Figures(shown) }
}
