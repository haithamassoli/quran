package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzGoal
import com.haithamassoli.aywabayan.core.hifz.HifzGoalKind
import com.haithamassoli.aywabayan.core.hifz.HifzPath
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.SectionTitle
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_again
import com.haithamassoli.aywabayan.ui.resources.hifz_again_confirm
import com.haithamassoli.aywabayan.ui.resources.hifz_again_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_goal
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_in
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_kind_exam
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_kind_taraweeh
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_nights
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_none
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_when
import com.haithamassoli.aywabayan.ui.resources.hifz_known_edit
import com.haithamassoli.aywabayan.ui.resources.hifz_more_section
import com.haithamassoli.aywabayan.ui.resources.hifz_pause
import com.haithamassoli.aywabayan.ui.resources.hifz_pause_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_quiet
import com.haithamassoli.aywabayan.ui.resources.hifz_quiet_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_settings
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_from
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_to
import com.haithamassoli.aywabayan.ui.resources.hifz_time_begin
import com.haithamassoli.aywabayan.ui.resources.hifz_time_lesson
import com.haithamassoli.aywabayan.ui.resources.hifz_time_title
import com.haithamassoli.aywabayan.ui.resources.saved_cancel
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** «كم وقتك؟», the last question before the portions begin. */
@Composable
internal fun TimeScreen(
    path: HifzPath,
    picks: KnownPicks,
    onBack: () -> Unit,
    onBegin: () -> Unit,
    viewModel: HifzViewModel = koinViewModel(),
) {
    val saver = remember { Json { ignoreUnknownKeys = true } }
    // Only what the reader changed: until then it is worked out from the record, which may still be read.
    var saved by rememberSaveable { mutableStateOf<String?>(null) }
    val now = viewModel.state.collectAsStateWithLifecycle().value
    val before = now?.record?.plan ?: HifzPlan()
    val plan =
        remember(saved, before) {
            saved?.let { saver.decodeFromString<HifzPlan>(it) } ?: startingPlan(path, picks, before)
        }
    HifzScaffold(
        stringResource(Res.string.hifz_time_title),
        onBack,
        foot = {
            PrimaryButton(
                stringResource(Res.string.hifz_time_begin),
                enabled = now != null,
                onClick = {
                    val record = now?.record ?: return@PrimaryButton
                    // A beginner was not asked what they know, so nothing of it is taken away.
                    val said = if (path == HifzPath.BEGIN) emptyList() else picks.changes(record)
                    viewModel.changes.send(*said.toTypedArray(), HifzCommand.Begin(plan, emptyList()), then = onBegin)
                },
            )
        },
    ) {
        if (path == HifzPath.BEGIN) {
            Text(
                stringResource(Res.string.hifz_time_lesson),
                color = AyWaBayanThemeTokens.colors.secondaryText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        PlanFields(plan) { change -> saved = saver.encodeToString(change(plan)) }
    }
}

/** «إعدادات الخطة»: every answer of the start, changed at once, and what a plan can have besides. */
@Composable
internal fun PlanScreen(
    onBack: () -> Unit,
    openKnown: () -> Unit,
    startAgain: () -> Unit,
    viewModel: HifzViewModel = koinViewModel(),
) {
    val now = viewModel.state.collectAsStateWithLifecycle().value
    HifzScaffold(stringResource(Res.string.hifz_settings), onBack) {
        val plan = now?.record?.plan ?: return@HifzScaffold
        PlanFields(plan, viewModel.changes::changePlan)
        SectionTitle(Res.string.hifz_goal)
        GoalFields(plan, now.today) { goal -> viewModel.changes.changePlan { it.copy(goal = goal) } }
        SectionTitle(Res.string.hifz_more_section)
        HifzGroup {
            SettingsRow(
                stringResource(Res.string.hifz_known_edit),
                ListItemDefaults.shapes(),
                openKnown,
                counted(now.view.totals.known, PageForms).takeUnless { plan.quiet || now.view.totals.known == 0 },
            )
            PortionReminderRows()
            SettingsSwitchRow(
                stringResource(Res.string.hifz_pause),
                stringResource(Res.string.hifz_pause_hint),
                plan.paused,
                { paused -> viewModel.changes.changePlan { it.copy(paused = paused) } },
            )
            SettingsSwitchRow(
                stringResource(Res.string.hifz_quiet),
                stringResource(Res.string.hifz_quiet_hint),
                plan.quiet,
                { quiet -> viewModel.changes.changePlan { it.copy(quiet = quiet) } },
            )
            var asking by rememberSaveable { mutableStateOf(false) }
            SettingsRow(
                stringResource(Res.string.hifz_again),
                ListItemDefaults.shapes(),
                { asking = true },
                stringResource(Res.string.hifz_again_hint),
            )
            if (asking) {
                ConfirmDialog(
                    stringResource(Res.string.hifz_again),
                    stringResource(Res.string.hifz_again_confirm),
                    stringResource(Res.string.hifz_again),
                    stringResource(Res.string.saved_cancel),
                    { asking = false },
                    {
                        asking = false
                        startAgain()
                    },
                )
            }
        }
    }
}

/**
 * An exam on a day, or the nights of the taraweeh. The day is a count of days from today: a calendar would follow
 * the language of the device, and its digits.
 */
@Composable
private fun GoalFields(
    plan: HifzPlan,
    today: Int,
    change: (HifzGoal?) -> Unit,
) {
    val goal = plan.goal
    HifzGroup {
        ConnectedChoices(
            listOf(
                stringResource(Res.string.hifz_goal_none),
                stringResource(Res.string.hifz_goal_kind_exam),
                stringResource(Res.string.hifz_goal_kind_taraweeh),
            ),
            goal?.kind?.ordinal?.plus(1) ?: 0,
            { index ->
                val kind = HifzGoalKind.entries.getOrNull(index - 1)
                change(kind?.let { goal?.copy(kind = it) ?: HifzGoal(it, today + DAYS_IN_MONTH) })
            },
        )
        if (goal == null) return@HifzGroup
        NumberRow(
            stringResource(Res.string.hifz_goal_in),
            (goal.day - today).coerceAtLeast(1),
            FARTHEST_GOAL,
            ListItemDefaults.shapes(),
            { stringResource(Res.string.hifz_goal_when, counted(it, DayForms), dateText(today + it)) },
        ) { days -> change(goal.copy(day = today + days)) }
        PageRows(goal.firstPage, goal.lastPage) { first, last -> change(goal.copy(firstPage = first, lastPage = last)) }
        if (goal.kind == HifzGoalKind.TARAWEEH) {
            NumberRow(
                stringResource(Res.string.hifz_goal_nights),
                goal.nights,
                DAYS_IN_MONTH,
                ListItemDefaults.shapes(),
            ) { nights -> change(goal.copy(nights = nights)) }
        }
    }
}

/** Two pages in order: moving one past the other takes it along. */
@Composable
internal fun PageRows(
    first: Int,
    last: Int,
    change: (Int, Int) -> Unit,
) {
    NumberRow(stringResource(Res.string.hifz_setup_from), first, Mushaf.PAGE_COUNT, ListItemDefaults.shapes()) {
        change(it, maxOf(it, last))
    }
    NumberRow(stringResource(Res.string.hifz_setup_to), last, Mushaf.PAGE_COUNT, ListItemDefaults.shapes()) {
        change(minOf(it, first), it)
    }
}

private const val DAYS_IN_MONTH = 30
private const val FARTHEST_GOAL = 999
