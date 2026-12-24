package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzOrder
import com.haithamassoli.aywabayan.core.hifz.HifzPath
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsChoicesRow
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_cycle
import com.haithamassoli.aywabayan.ui.resources.hifz_cycle_days
import com.haithamassoli.aywabayan.ui.resources.hifz_cycle_round
import com.haithamassoli.aywabayan.ui.resources.hifz_cycle_time
import com.haithamassoli.aywabayan.ui.resources.hifz_new_half
import com.haithamassoli.aywabayan.ui.resources.hifz_new_lines
import com.haithamassoli.aywabayan.ui.resources.hifz_new_none
import com.haithamassoli.aywabayan.ui.resources.hifz_new_now
import com.haithamassoli.aywabayan.ui.resources.hifz_new_page
import com.haithamassoli.aywabayan.ui.resources.hifz_order
import com.haithamassoli.aywabayan.ui.resources.hifz_order_backward
import com.haithamassoli.aywabayan.ui.resources.hifz_order_forward
import com.haithamassoli.aywabayan.ui.resources.hifz_order_page
import com.haithamassoli.aywabayan.ui.resources.hifz_time_days
import com.haithamassoli.aywabayan.ui.resources.hifz_time_minutes
import com.haithamassoli.aywabayan.ui.resources.hifz_time_new
import com.haithamassoli.aywabayan.ui.resources.hifz_time_other
import com.haithamassoli.aywabayan.ui.resources.hifz_time_review
import com.haithamassoli.aywabayan.ui.resources.hifz_weekday_0
import com.haithamassoli.aywabayan.ui.resources.hifz_weekday_1
import com.haithamassoli.aywabayan.ui.resources.hifz_weekday_2
import com.haithamassoli.aywabayan.ui.resources.hifz_weekday_3
import com.haithamassoli.aywabayan.ui.resources.hifz_weekday_4
import com.haithamassoli.aywabayan.ui.resources.hifz_weekday_5
import com.haithamassoli.aywabayan.ui.resources.hifz_weekday_6
import com.haithamassoli.aywabayan.ui.resources.hifz_weekday_short_0
import com.haithamassoli.aywabayan.ui.resources.hifz_weekday_short_1
import com.haithamassoli.aywabayan.ui.resources.hifz_weekday_short_2
import com.haithamassoli.aywabayan.ui.resources.hifz_weekday_short_3
import com.haithamassoli.aywabayan.ui.resources.hifz_weekday_short_4
import com.haithamassoli.aywabayan.ui.resources.hifz_weekday_short_5
import com.haithamassoli.aywabayan.ui.resources.hifz_weekday_short_6
import org.jetbrains.compose.resources.stringResource

/** A plan to start from for each answer to «أين أنت من الحفظ؟», which the reader changes on the next screen. */
internal fun startingPlan(
    path: HifzPath,
    picks: KnownPicks,
): HifzPlan {
    // Someone who knows «الناس» and not «البقرة» came up from the end, as most are taught.
    val upwards = MushafUnits.all.last().id in picks.units && MushafUnits.ofPage(2).none { it.id in picks.units }
    val plan =
        when (path) {
            HifzPath.BEGIN -> HifzPlan(path, newLines = FEW_LINES)
            HifzPath.CONTINUE -> HifzPlan(path, newLines = FEW_LINES)
            HifzPath.RESTORE -> HifzPlan(path)
            HifzPath.MAINTAIN -> HifzPlan(path, cycle = Cycles[1])
        }
    return if (upwards) plan.copy(order = HifzOrder.BACKWARD) else plan
}

/** The time, the days and the new lines of a plan: the same questions when it is made and when it is changed. */
@Composable
internal fun PlanFields(
    plan: HifzPlan,
    change: ((HifzPlan) -> HifzPlan) -> Unit,
) {
    HifzGroup {
        if (plan.path == HifzPath.MAINTAIN) CycleRows(plan, change)
        if (plan.cycle == null) MinuteRows(plan, change)
        SegmentedListItem(
            shapes = ListItemDefaults.shapes(),
            colors = settingsItemColors(),
            supportingContent = { Weekdays(plan.weekdays) { days -> change { it.copy(weekdays = days) } } },
        ) { Text(stringResource(Res.string.hifz_time_days)) }
        if (plan.path != HifzPath.MAINTAIN) NewRows(plan, change)
    }
}

@Composable
private fun CycleRows(
    plan: HifzPlan,
    change: ((HifzPlan) -> HifzPlan) -> Unit,
) {
    val cycle = plan.cycle
    SettingsChoicesRow(
        stringResource(Res.string.hifz_cycle),
        listOf(stringResource(Res.string.hifz_cycle_round), stringResource(Res.string.hifz_cycle_time)),
        if (cycle == null) 1 else 0,
        { index -> change { it.copy(cycle = if (index == 0) Cycles[1] else null) } },
        ListItemDefaults.shapes(),
    )
    if (cycle != null) {
        SettingsChoicesRow(
            stringResource(Res.string.hifz_cycle_days),
            Cycles.map { counted(it, DayForms) },
            Cycles.indexOf(cycle),
            { index -> change { it.copy(cycle = Cycles[index]) } },
            ListItemDefaults.shapes(),
        )
    }
}

@Composable
private fun MinuteRows(
    plan: HifzPlan,
    change: ((HifzPlan) -> HifzPlan) -> Unit,
) {
    // «أخرى» stays chosen while its number happens to be one of the others.
    var other by rememberSaveable { mutableStateOf(plan.minutes !in Minutes) }
    SettingsChoicesRow(
        stringResource(Res.string.hifz_time_minutes),
        Minutes.map { it.toArabicIndicDigits() } + stringResource(Res.string.hifz_time_other),
        if (other) Minutes.size else Minutes.indexOf(plan.minutes),
        { index ->
            other = index == Minutes.size
            Minutes.getOrNull(index)?.let { minutes -> change { it.copy(minutes = minutes) } }
        },
        ListItemDefaults.shapes(),
    )
    if (other) {
        NumberRow(
            stringResource(Res.string.hifz_time_review),
            plan.minutes,
            MOST_MINUTES,
            ListItemDefaults.shapes(),
            { counted(it, MinuteForms) },
        ) { minutes -> change { it.copy(minutes = minutes) } }
    }
}

@Composable
private fun NewRows(
    plan: HifzPlan,
    change: ((HifzPlan) -> HifzPlan) -> Unit,
) {
    val at = NewLines.indexOf(plan.newLines)
    SegmentedListItem(
        shapes = ListItemDefaults.shapes(),
        colors = settingsItemColors(),
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ConnectedChoices(
                    listOf(
                        stringResource(Res.string.hifz_new_none),
                        stringResource(Res.string.hifz_new_lines),
                        stringResource(Res.string.hifz_new_half),
                        stringResource(Res.string.hifz_new_page),
                    ),
                    at,
                    { index -> change { it.copy(newLines = NewLines[index], newFrom = null) } },
                    Modifier.padding(top = 8.dp),
                )
                // Halved from the advice, it is none of the four.
                if (at < 0) Text(stringResource(Res.string.hifz_new_now, counted(plan.newLines, LineForms)))
            }
        },
    ) { Text(stringResource(Res.string.hifz_time_new)) }
    if (plan.newLines == 0) return
    SettingsChoicesRow(
        stringResource(Res.string.hifz_order),
        listOf(stringResource(Res.string.hifz_order_forward), stringResource(Res.string.hifz_order_backward)),
        plan.order.ordinal,
        { index -> change { it.copy(order = HifzOrder.entries[index]) } },
        ListItemDefaults.shapes(),
    )
    if (plan.order == HifzOrder.FORWARD) {
        NumberRow(
            stringResource(Res.string.hifz_order_page),
            plan.start,
            Mushaf.PAGE_COUNT,
            ListItemDefaults.shapes(),
        ) { page -> change { it.copy(start = page) } }
    }
}

/** Seven round toggles, from Saturday as the week is read in Arabic. The last day left cannot be taken away. */
@Composable
private fun Weekdays(
    days: Set<Int>,
    change: (Set<Int>) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (day in WeekFromSaturday) {
            val checked = day in days
            val name = stringResource(WeekdayNames[day])
            val scheme = MaterialTheme.colorScheme
            Surface(
                checked = checked,
                onCheckedChange = {
                    if (it) {
                        change(days + day)
                    } else if (days.size > 1) {
                        change(days - day)
                    }
                },
                shape = if (checked) CircleShape else RoundedCornerShape(14.dp),
                color = if (checked) scheme.primary else scheme.surfaceVariant,
                contentColor = if (checked) scheme.onPrimary else scheme.onSurface,
                modifier = Modifier.weight(1f).height(48.dp).semantics { contentDescription = name },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(WeekdayLetters[day]),
                        Modifier.clearAndSetSemantics {},
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
            }
        }
    }
}

private const val FEW_LINES = 3
private const val MOST_MINUTES = 180
private val Minutes = listOf(10, 20, 40)
private val Cycles = listOf(7, 10, 15, 30)
private val NewLines = listOf(0, FEW_LINES, 8, 15)
private val WeekFromSaturday = listOf(6, 0, 1, 2, 3, 4, 5)

/** By [HifzPlan.weekdays], which count from Sunday. */
private val WeekdayNames =
    listOf(
        Res.string.hifz_weekday_0,
        Res.string.hifz_weekday_1,
        Res.string.hifz_weekday_2,
        Res.string.hifz_weekday_3,
        Res.string.hifz_weekday_4,
        Res.string.hifz_weekday_5,
        Res.string.hifz_weekday_6,
    )
private val WeekdayLetters =
    listOf(
        Res.string.hifz_weekday_short_0,
        Res.string.hifz_weekday_short_1,
        Res.string.hifz_weekday_short_2,
        Res.string.hifz_weekday_short_3,
        Res.string.hifz_weekday_short_4,
        Res.string.hifz_weekday_short_5,
        Res.string.hifz_weekday_short_6,
    )
