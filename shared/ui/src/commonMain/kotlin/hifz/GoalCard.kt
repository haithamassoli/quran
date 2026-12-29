package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzGoalKind
import com.haithamassoli.aywabayan.core.hifz.HifzGoalView
import com.haithamassoli.aywabayan.core.hifz.HifzTargetView
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.Chevron
import com.haithamassoli.aywabayan.ui.designsystem.components.Hint
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.components.SecondaryButton
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.navigation.HifzGoalRoute
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_done
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_done_line
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_left
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_left_days
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_when
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_when_late
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_when_now
import com.haithamassoli.aywabayan.ui.resources.hifz_goal
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_exam
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_exam_today
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_late
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_left
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_ready
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_taraweeh
import com.haithamassoli.aywabayan.ui.resources.hifz_tonight
import com.haithamassoli.aywabayan.ui.resources.plans_adjust
import org.jetbrains.compose.resources.stringResource

/** What the reader set out for and where they stand on the way to it. It opens «هدفي»; a late plan can be put right here. */
@Composable
internal fun GoalCard(
    now: HifzNow,
    changes: HifzChanges,
    doors: HifzDoors,
) {
    val view = now.view
    val quiet = now.record.plan.quiet
    val (title, line) = view.target?.words(now) ?: view.goal?.words(quiet, view.today.paused) ?: return
    val late = view.late
    var choosing by rememberSaveable { mutableStateOf(false) }
    val open = { doors.open(HifzGoalRoute()) }
    val adjust =
        @Composable {
            SecondaryButton(
                stringResource(Res.string.plans_adjust),
                { if (late?.raise == null && late?.move == null) open() else choosing = true },
            )
        }
    // A phone on its side has the width for the button, and not the height.
    val beside = late != null && LocalWindowShape.current.sideways
    RoundCard(onClick = open) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(Res.string.hifz_goal),
                    color = AyWaBayanThemeTokens.colors.tint,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
                Text(title, style = MaterialTheme.typography.titleLargeEmphasized)
                if (line != null) Hint(line)
            }
            if (beside) adjust() else Chevron()
        }
        if (late != null && !beside) Column(Modifier.padding(top = 8.dp)) { adjust() }
    }
    when {
        !choosing -> Unit

        // In time again meanwhile, on another device. Left open, it would come back by itself the next time.
        late == null -> LaunchedEffect(Unit) { choosing = false }

        else -> LateSheet(now, late, adopt = { changes.send(HifzCommand.Plan(it)) }) { choosing = false }
    }
}

@Composable
private fun HifzTargetView.words(now: HifzNow): Pair<String, String?> {
    val what = aimText(target.scope)
    return when {
        pagesLeft == 0 -> {
            stringResource(Res.string.hifz_aim_done, what) to stringResource(Res.string.hifz_aim_done_line)
        }

        // Without the counts: only that something is to be decided, and of a day that is over not even that it was late.
        now.record.plan.quiet -> {
            val slow = now.view.late != null && (daysLeft ?: 0) >= 0
            what to if (slow) stringResource(Res.string.hifz_goal_late) else null
        }

        else -> {
            what to listOfNotNull(left(), whenDone(now.today, now.view.today.paused)).joinToString(" ")
        }
    }
}

/** «بقي ٣١ يومًا و١٦ صفحة.» */
@Composable
private fun HifzTargetView.left(): String {
    val days = daysLeft
    val pages = counted(pagesLeft, PageForms)
    return if (days != null && days > 0) {
        stringResource(Res.string.hifz_aim_left_days, counted(days, DayFormsSubject), pages)
    } else {
        stringResource(Res.string.hifz_aim_left, pages)
    }
}

/** The day it is memorized on, beside the one chosen while that is still to come: a day that is over is only moved. */
@Composable
private fun HifzTargetView.whenDone(
    today: Int,
    paused: Boolean,
): String? {
    val end = end
    val by = target.by
    return when {
        paused -> {
            null
        }

        end == null -> {
            if (onTime) null else stringResource(Res.string.hifz_goal_late)
        }

        onTime || by == null -> {
            stringResource(Res.string.hifz_aim_when, dateText(end, today))
        }

        by < today -> {
            stringResource(Res.string.hifz_aim_when_now, dateText(end, today))
        }

        else -> {
            stringResource(Res.string.hifz_aim_when_late, dateText(end, today), counted(end - by, LateForms))
        }
    }
}

@Composable
private fun HifzGoalView.words(
    quiet: Boolean,
    paused: Boolean,
): Pair<String, String?> {
    val title =
        when {
            tonight.isNotEmpty() -> stringResource(Res.string.hifz_tonight, pagesText(tonight))
            daysLeft <= 0 -> stringResource(Res.string.hifz_goal_exam_today)
            goal.kind == HifzGoalKind.EXAM -> stringResource(Res.string.hifz_goal_exam, counted(daysLeft, DayForms))
            else -> stringResource(Res.string.hifz_goal_taraweeh, counted(daysLeft, DayForms))
        }
    val late = if (onTime || paused || daysLeft <= 0) null else stringResource(Res.string.hifz_goal_late)
    return title to listOfNotNull(if (quiet) null else left(), late).joinToString(" ").ifEmpty { null }
}

/** What is left of an exam or of the nights to memorize; nothing once they have begun. */
@Composable
internal fun HifzGoalView.left(): String? =
    when {
        daysLeft <= 0 -> {
            null
        }

        pagesLeft == 0 -> {
            stringResource(Res.string.hifz_goal_ready)
        }

        else -> {
            stringResource(
                Res.string.hifz_goal_left,
                counted(pagesLeft, PageForms),
                counted(linesADay, LineForms),
            )
        }
    }

private fun pagesText(pages: List<Int>): String {
    val first = pages.first().toArabicIndicDigits()
    return if (pages.size == 1) first else "$first–${pages.last().toArabicIndicDigits()}"
}
