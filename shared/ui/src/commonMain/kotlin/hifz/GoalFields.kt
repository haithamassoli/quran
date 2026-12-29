package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.hifz.HifzGoal
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundGroup
import com.haithamassoli.aywabayan.ui.designsystem.components.SectionTitle
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsChoicesRow
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_by_amount
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_by_date
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_plan
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_what
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_in
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_nights
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_when
import com.haithamassoli.aywabayan.ui.resources.hifz_time_days
import com.haithamassoli.aywabayan.ui.resources.hifz_time_new
import com.haithamassoli.aywabayan.ui.resources.hifz_today
import com.haithamassoli.aywabayan.ui.resources.wird_scope_from
import com.haithamassoli.aywabayan.ui.resources.wird_scope_to
import com.haithamassoli.aywabayan.ui.wird.ChoiceRow
import com.haithamassoli.aywabayan.ui.wird.DaysRow
import org.jetbrains.compose.resources.stringResource

/** «ماذا تحفظ؟» and its plan: so much a day, or a day to have it by, which begins at the [end] of the amount. */
@Composable
internal fun AimFields(
    now: HifzNow,
    draft: AimDraft,
    end: Int?,
    change: (AimDraft) -> Unit,
) {
    SectionTitle(Res.string.hifz_aim_what)
    RoundGroup {
        ChoicesRow(AimParts.entries.map { stringResource(it.label) }, draft.parts.ordinal) {
            change(draft.of(AimParts.entries[it]))
        }
        Ends(draft, change)
    }
    SectionTitle(Res.string.hifz_aim_plan)
    RoundGroup {
        val by = draft.by
        ChoicesRow(
            listOf(stringResource(Res.string.hifz_aim_by_amount), stringResource(Res.string.hifz_aim_by_date)),
            if (by == null) 0 else 1,
        ) { change(draft.copy(by = if (it == 0) null else end ?: (now.today + DAYS_IN_MONTH))) }
        if (by == null) {
            // The reader's own amount, which «خطتك» or a way out of being late can have made another than the usual.
            val amounts = (Amounts + now.record.plan.newLines + draft.lines).filter { it > 0 }.distinct().sorted()
            SettingsChoicesRow(
                stringResource(Res.string.hifz_time_new),
                amounts.map { amountText(it) },
                amounts.indexOf(draft.lines),
                { change(draft.copy(lines = amounts[it])) },
                ListItemDefaults.shapes(),
            )
        } else {
            DayRow(by, now.today) { change(draft.copy(by = it)) }
        }
        DaysRow(Res.string.hifz_time_days, draft.weekdays) { change(draft.copy(weekdays = it)) }
    }
}

/** Choices that the title over their group already names. */
@Composable
private fun ChoicesRow(
    labels: List<String>,
    selected: Int,
    choose: (Int) -> Unit,
) {
    SegmentedListItem(shapes = ListItemDefaults.shapes(), colors = settingsItemColors()) {
        ConnectedChoices(labels, selected, choose)
    }
}

/** The first and the last surah, juz or page. */
@Composable
private fun Ends(
    draft: AimDraft,
    change: (AimDraft) -> Unit,
) {
    if (draft.parts == AimParts.PAGES) {
        PageRows(draft.from, draft.to) { first, last -> change(draft.copy(from = first, to = last)) }
        return
    }
    val juzs = draft.parts == AimParts.JUZ
    val count = if (juzs) MushafUnits.JUZS else TOTAL_SURAHS
    val label: @Composable (Int) -> String = { if (juzs) juzName(it) else surahName(it) }
    ChoiceRow(Res.string.wird_scope_from, draft.from, 1..count, label) { change(draft.startingAt(it)) }
    ChoiceRow(Res.string.wird_scope_to, draft.to, draft.from..count, label) { change(draft.copy(to = it)) }
}

/** The day of an exam or the first night of the taraweeh, and the pages it is about. */
@Composable
internal fun GoalFields(
    draft: AimDraft,
    today: Int,
    change: (HifzGoal) -> Unit,
) {
    val goal = draft.goal
    RoundGroup {
        DayRow(goal.day, today) { change(goal.copy(day = it)) }
        PageRows(goal.firstPage, goal.lastPage) { first, last -> change(goal.copy(firstPage = first, lastPage = last)) }
        if (draft.tab == AimTab.TARAWEEH) {
            NumberRow(stringResource(Res.string.hifz_goal_nights), goal.nights, DAYS_IN_MONTH) { nights ->
                change(goal.copy(nights = nights))
            }
        }
    }
}

/** A [day] as a count of days from today: a calendar would follow the language of the device, and its digits. */
@Composable
private fun DayRow(
    day: Int,
    today: Int,
    change: (Int) -> Unit,
) {
    val left = day - today
    val date = dateText(day, today)
    NumberRow(
        stringResource(Res.string.hifz_goal_in),
        when {
            left > 0 -> stringResource(Res.string.hifz_goal_when, counted(left, DayForms), date)
            left == 0 -> stringResource(Res.string.hifz_goal_when, stringResource(Res.string.hifz_today), date)
            else -> date
        },
        // Once the day has come, only a number the reader writes moves it: closing the dialog must not.
        left.takeIf { it > 0 },
        FARTHEST_GOAL,
    ) { days -> change(today + days) }
}

private val Amounts = listOf(3, HALF_PAGE, WHOLE_PAGE)
private const val FARTHEST_GOAL = 999
