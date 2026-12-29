package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzTemplate
import com.haithamassoli.aywabayan.core.hifz.planning
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.FirstDays
import com.haithamassoli.aywabayan.ui.designsystem.components.Hint
import com.haithamassoli.aywabayan.ui.designsystem.components.PrimaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.QuietButton
import com.haithamassoli.aywabayan.ui.designsystem.components.SecondaryButton
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_done
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_end
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_nearest
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_remove
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_save
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_short
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_week
import com.haithamassoli.aywabayan.ui.resources.hifz_goal
import com.haithamassoli.aywabayan.ui.resources.wird_a_day
import com.haithamassoli.aywabayan.ui.wird.DAYS_IN_WEEK
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * «هدفي»: something to memorize, an exam or the nights of the taraweeh. A draft until the button at the foot saves it,
 * so that what it comes to is seen first; [template] fills it in for a reader who came from a ready target.
 */
@Composable
internal fun GoalScreen(
    template: HifzTemplate?,
    onBack: () -> Unit,
    saved: () -> Unit,
    viewModel: HifzViewModel = koinViewModel(),
) {
    val now = viewModel.state.collectAsStateWithLifecycle().value
    if (now == null) {
        HifzScaffold(stringResource(Res.string.hifz_goal), onBack) {}
    } else {
        GoalPage(now, template, viewModel.changes, onBack, saved)
    }
}

@Composable
private fun GoalPage(
    now: HifzNow,
    template: HifzTemplate?,
    changes: HifzChanges,
    onBack: () -> Unit,
    saved: () -> Unit,
) {
    var draft by rememberSerializable { mutableStateOf(aimDraftOf(now, template)) }
    // The last one stays until the next is worked out, or the foot would come and go with every tap.
    val outcome by produceState<AimOutcome?>(null, now.record, now.today, draft) {
        value = withContext(Dispatchers.Default) { draft.comesTo(now.record, now.today) }
    }
    val plan = now.record.plan
    HifzPanes(
        stringResource(Res.string.hifz_goal),
        onBack,
        header = {
            ConnectedChoices(
                AimTab.entries.map { stringResource(it.label) },
                draft.tab.ordinal,
                { draft = draft.copy(tab = AimTab.entries[it]) },
            )
        },
        foot = {
            GoalFoot(
                now,
                outcome,
                choose = { draft = draft.copy(by = it) },
                // Not one that was worked out for what the reader has just changed.
                save = { shown ->
                    shown.plan?.takeIf { shown.draft == draft }?.let {
                        changes.send(now.record.planning(it), then = saved)
                    }
                },
            )
        },
        first = {
            if (draft.tab == AimTab.HIFZ) {
                // The day the amount leads to is the one to move from.
                AimFields(now, draft, end = outcome?.target?.end) { draft = it }
            } else {
                GoalFields(draft, now.today) { draft = draft.copy(goal = it) }
            }
        },
        second = {
            FirstDays(firstDays(outcome?.days.orEmpty(), now.today, plan.quiet))
            if (plan.target != null || plan.goal != null) {
                QuietButton(
                    stringResource(Res.string.hifz_aim_remove),
                    { changes.send(HifzCommand.Plan(plan.withoutAim()), then = onBack) },
                )
            }
        },
    )
}

/** What the draft comes to, over the button that saves it; for a day that is too near, the nearest that is not. */
@Composable
private fun ColumnScope.GoalFoot(
    now: HifzNow,
    outcome: AimOutcome?,
    choose: (Int) -> Unit,
    save: (AimOutcome) -> Unit,
) {
    if (outcome != null) {
        val (title, line) = outcome.words(now)
        Column(Modifier.padding(horizontal = 4.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
            if (line != null) Hint(line)
        }
    }
    val nearest = outcome?.nearest
    if (nearest != null) {
        SecondaryButton(
            stringResource(Res.string.hifz_aim_nearest, dateText(nearest, now.today)),
            { choose(nearest) },
            Modifier.fillMaxWidth(),
        )
    } else {
        PrimaryButton(
            stringResource(Res.string.hifz_aim_save),
            { outcome?.let(save) },
            enabled = outcome?.ready == true,
        )
    }
}

@Composable
private fun AimOutcome.words(now: HifzNow): Pair<String?, String?> {
    val what = aimText(draft.scope)
    val end = target?.end
    return when {
        draft.tab != AimTab.HIFZ -> null to goal?.takeUnless { now.record.plan.quiet }?.left()
        known -> stringResource(Res.string.hifz_aim_done, what) to null
        plan == null -> stringResource(Res.string.hifz_aim_short) to null
        end == null -> null to plan.paceText()
        else -> stringResource(Res.string.hifz_aim_end, what, dateText(end, now.today)) to plan.paceText()
    }
}

/** «نصف صفحة في اليوم، ٦ أيام في الأسبوع». */
@Composable
private fun HifzPlan.paceText(): String {
    val amount = amountText(newLines)
    return if (weekdays.size == DAYS_IN_WEEK) {
        stringResource(Res.string.wird_a_day, amount)
    } else {
        stringResource(Res.string.hifz_aim_week, amount, counted(weekdays.size, DayForms))
    }
}
