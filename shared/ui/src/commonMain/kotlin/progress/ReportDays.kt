package com.haithamassoli.aywabayan.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.progress.ActiveDay
import com.haithamassoli.aywabayan.core.progress.ProgressReport
import com.haithamassoli.aywabayan.core.wird.weekdayOf
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.WeekdayNames
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.progress_day
import com.haithamassoli.aywabayan.ui.resources.progress_report_day
import com.haithamassoli.aywabayan.ui.resources.progress_report_day_pages
import com.haithamassoli.aywabayan.ui.resources.progress_report_day_recited
import com.haithamassoli.aywabayan.ui.resources.progress_report_day_time
import com.haithamassoli.aywabayan.ui.resources.progress_report_day_yes
import com.haithamassoli.aywabayan.ui.resources.progress_report_days
import com.haithamassoli.aywabayan.ui.wird.timeText
import org.jetbrains.compose.resources.stringResource

/** The week day by day: only those with something on them, as a list of empty ones would be one of what was missed. */
@Composable
internal fun ReportDays(report: ProgressReport) =
    Part(Res.string.progress_report_days) {
        val recites = report.days.any { it.recited }
        Column {
            DayRow {
                val bold = FontWeight.Bold
                Words(stringResource(Res.string.progress_report_day), Modifier.weight(DAY_WEIGHT), weight = bold)
                Words(stringResource(Res.string.progress_report_day_pages), Modifier.weight(1f), weight = bold)
                Words(stringResource(Res.string.progress_report_day_time), Modifier.weight(1f), weight = bold)
                if (recites) {
                    Words(
                        stringResource(Res.string.progress_report_day_recited),
                        Modifier.weight(1f),
                        weight = bold,
                    )
                }
            }
            for (day in report.days) DayRow { DayCells(day, report.to, recites) }
        }
    }

@Composable
private fun RowScope.DayCells(
    day: ActiveDay,
    today: Int,
    recites: Boolean,
) {
    val name = stringResource(WeekdayNames[weekdayOf(day.day)])
    Words(stringResource(Res.string.progress_day, name, dateText(day.day, today)), Modifier.weight(DAY_WEIGHT))
    Words(if (day.pages > 0) counted(day.pages, PageForms) else "", Modifier.weight(1f))
    Words(if (day.minutes > 0) timeText(day.minutes) else "", Modifier.weight(1f))
    if (recites) {
        Words(if (day.recited) stringResource(Res.string.progress_report_day_yes) else "", Modifier.weight(1f))
    }
}

@Composable
private fun DayRow(cells: @Composable RowScope.() -> Unit) {
    Column {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            content = cells,
        )
        Rule(Ink.line)
    }
}

private const val DAY_WEIGHT = 1.4f
