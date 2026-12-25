package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzDayMode
import com.haithamassoli.aywabayan.core.hifz.HifzGoalKind
import com.haithamassoli.aywabayan.core.hifz.HifzGoalView
import com.haithamassoli.aywabayan.core.hifz.HifzToday
import com.haithamassoli.aywabayan.core.hifz.pairOf
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.navigation.HifzKnownRoute
import com.haithamassoli.aywabayan.ui.navigation.HifzTestRoute
import com.haithamassoli.aywabayan.ui.navigation.SessionLink
import com.haithamassoli.aywabayan.ui.reader.SectionTitle
import com.haithamassoli.aywabayan.ui.reader.recitationPlace
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_away_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_away_light
import com.haithamassoli.aywabayan.ui.resources.hifz_away_title
import com.haithamassoli.aywabayan.ui.resources.hifz_begin
import com.haithamassoli.aywabayan.ui.resources.hifz_check_start
import com.haithamassoli.aywabayan.ui.resources.hifz_done
import com.haithamassoli.aywabayan.ui.resources.hifz_empty_add
import com.haithamassoli.aywabayan.ui.resources.hifz_empty_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_empty_title
import com.haithamassoli.aywabayan.ui.resources.hifz_finished_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_finished_title
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_exam
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_exam_today
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_late
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_left
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_ready
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_taraweeh
import com.haithamassoli.aywabayan.ui.resources.hifz_history_line
import com.haithamassoli.aywabayan.ui.resources.hifz_juz
import com.haithamassoli.aywabayan.ui.resources.hifz_lesson_left
import com.haithamassoli.aywabayan.ui.resources.hifz_light
import com.haithamassoli.aywabayan.ui.resources.hifz_light_now
import com.haithamassoli.aywabayan.ui.resources.hifz_light_rest
import com.haithamassoli.aywabayan.ui.resources.hifz_minutes_left
import com.haithamassoli.aywabayan.ui.resources.hifz_next_run
import com.haithamassoli.aywabayan.ui.resources.hifz_normal
import com.haithamassoli.aywabayan.ui.resources.hifz_optional
import com.haithamassoli.aywabayan.ui.resources.hifz_paused_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_paused_resume
import com.haithamassoli.aywabayan.ui.resources.hifz_paused_title
import com.haithamassoli.aywabayan.ui.resources.hifz_rest_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_rest_recite
import com.haithamassoli.aywabayan.ui.resources.hifz_rest_title
import com.haithamassoli.aywabayan.ui.resources.hifz_resume
import com.haithamassoli.aywabayan.ui.resources.hifz_similar_due
import com.haithamassoli.aywabayan.ui.resources.hifz_tonight
import com.haithamassoli.aywabayan.ui.resources.ic_check
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** What there is to do today, and why. One state shows at a time; what the app suggests comes after the portion. */
@Composable
internal fun ColumnScope.TodaySection(
    now: HifzNow,
    changes: HifzChanges,
    doors: HifzDoors,
) {
    val view = now.view
    val today = view.today
    val quiet = now.record.plan.quiet
    if (view.away != null && today.done == 0 && !today.paused) WelcomeBack(now, changes, doors)
    Standing(today, quiet)
    view.goal?.let { GoalLine(it, quiet) }
    if (today.mode == HifzDayMode.LIGHT && today.total > 0) Quiet(stringResource(Res.string.hifz_light_now))
    Runs(today, doors)
    // The same days that have a usual portion: a lighter one, or a welcome back, asks for less and not for more.
    val usual = today.mode == HifzDayMode.NORMAL && !today.paused && (view.away == null || today.done > 0)
    if (usual) DuePairs(now.due, doors)
    Suggestions(now, changes, doors)
}

/** After some days away: less for today, or a look at what is left of the memorization. */
@Composable
private fun WelcomeBack(
    now: HifzNow,
    changes: HifzChanges,
    doors: HifzDoors,
) {
    Suggestion(Res.string.hifz_away_title, stringResource(Res.string.hifz_away_hint)) {
        if (now.view.today.mode != HifzDayMode.LIGHT) {
            TextButton(onClick = { changes.send(HifzCommand.Day(HifzDayMode.LIGHT)) }) {
                Text(stringResource(Res.string.hifz_away_light))
            }
        }
        val unsure = remember(now) { now.record.untestedJuzs().firstOrNull() }
        if (unsure != null) {
            val name = stringResource(Res.string.hifz_juz, unsure.toArabicIndicDigits())
            TextButton(onClick = { doors.open(HifzTestRoute(placementOf(unsure))) }) {
                Text(stringResource(Res.string.hifz_check_start, name))
            }
        }
    }
}

/** Where the day stands: how far its portion is, or why it has none. */
@Composable
private fun Standing(
    today: HifzToday,
    quiet: Boolean,
) {
    when {
        today.paused -> {
            Standstill(Res.string.hifz_paused_title, Res.string.hifz_paused_hint)
        }

        today.total == 0 && today.mode == HifzDayMode.REST -> {
            Standstill(Res.string.hifz_rest_title, Res.string.hifz_rest_hint)
        }

        today.total == 0 -> {
            Standstill(Res.string.hifz_empty_title, Res.string.hifz_empty_hint)
        }

        else -> {
            Hero(today, quiet)
        }
    }
}

/** The one thing to do now, under the thumb. */
@Composable
internal fun todayFoot(
    now: HifzNow,
    changes: HifzChanges,
    doors: HifzDoors,
): (@Composable ColumnScope.() -> Unit)? {
    val today = now.view.today
    val nothing = today.total == 0
    return when {
        today.paused -> {
            {
                PrimaryButton(
                    stringResource(Res.string.hifz_paused_resume),
                    { changes.changePlan { it.copy(paused = false) } },
                )
            }
        }

        nothing && today.mode == HifzDayMode.REST -> {
            {
                PrimaryButton(
                    stringResource(Res.string.hifz_rest_recite),
                    { changes.send(HifzCommand.Day(HifzDayMode.NORMAL)) },
                )
            }
        }

        nothing -> {
            { PrimaryButton(stringResource(Res.string.hifz_empty_add), { doors.open(HifzKnownRoute()) }) }
        }

        // Five minutes are done and there may be time for the rest after all.
        today.done == today.total && today.mode == HifzDayMode.LIGHT -> {
            {
                SecondaryButton(
                    stringResource(Res.string.hifz_light_rest),
                    { changes.send(HifzCommand.Day(HifzDayMode.NORMAL)) },
                    Modifier.fillMaxWidth(),
                )
            }
        }

        today.done == today.total -> {
            null
        }

        else -> {
            { BeginButtons(today, changes, doors) }
        }
    }
}

@Composable
private fun BeginButtons(
    today: HifzToday,
    changes: HifzChanges,
    doors: HifzDoors,
) {
    val light = today.mode == HifzDayMode.LIGHT
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PrimaryButton(
            stringResource(if (today.done == 0) Res.string.hifz_begin else Res.string.hifz_resume),
            { doors.read(SessionLink()) },
            Modifier.weight(1f).fillMaxHeight(),
        )
        SecondaryButton(
            stringResource(if (light) Res.string.hifz_normal else Res.string.hifz_light),
            { changes.send(HifzCommand.Day(if (light) HifzDayMode.NORMAL else HifzDayMode.LIGHT)) },
            Modifier.fillMaxHeight(),
        )
    }
}

@Composable
private fun Hero(
    today: HifzToday,
    quiet: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val finished = today.done == today.total
    HifzCard(color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PortionRing(today.done, today.total, quiet)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val next = today.runs.firstOrNull { !it.done }
                Text(
                    when {
                        finished -> stringResource(Res.string.hifz_finished_title)
                        today.minutes == 0 -> stringResource(Res.string.hifz_lesson_left)
                        else -> stringResource(Res.string.hifz_minutes_left, counted(today.minutes, MinuteForms))
                    },
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                Text(
                    next?.let { stringResource(Res.string.hifz_next_run, runPlace(it)) }
                        ?: stringResource(Res.string.hifz_finished_hint),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/** A day with nothing to recite, said in words: an empty ring would look like a debt. */
@Composable
private fun Standstill(
    title: StringResource,
    line: StringResource,
) {
    val scheme = MaterialTheme.colorScheme
    HifzCard(color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer) {
        Text(stringResource(title), style = MaterialTheme.typography.titleLargeEmphasized)
        Text(stringResource(line), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ColumnScope.Runs(
    today: HifzToday,
    doors: HifzDoors,
) {
    for ((part, runs) in today.runs.groupBy { it.part }) {
        SectionTitle(part.label)
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            runs.forEachIndexed { index, run ->
                val done = stringResource(Res.string.hifz_done)
                HifzRow(
                    runPlace(run),
                    reasonText(run.reason, run.count),
                    // Only what is left: a second tap on a page already recited would grade it twice.
                    onClick = { doors.read(SessionLink(run.items.first().key)) }.takeUnless { run.done },
                    modifier = if (run.done) Modifier.semantics { stateDescription = done } else Modifier,
                    shape = joinedShape(index, runs.size),
                    trailing = {
                        if (run.done) {
                            Icon(painterResource(Res.drawable.ic_check), null, tint = AyWaBayanThemeTokens.colors.tint)
                        } else {
                            Chevron()
                        }
                    },
                )
            }
        }
    }
}

/** The similar ayahs the reader mixes, for who has a minute more: no part of the portion, nor of its ring. */
@Composable
private fun DuePairs(
    due: List<String>,
    doors: HifzDoors,
) {
    val (first, second) = due.firstOrNull()?.let(::pairOf) ?: return
    SectionTitle(Res.string.hifz_optional)
    HifzRow(
        stringResource(Res.string.hifz_similar_due),
        stringResource(Res.string.hifz_history_line, recitationPlace(first), recitationPlace(second)),
        onClick = { doors.open(HifzTestRoute(pairsTest(due))) },
    )
}

@Composable
private fun GoalLine(
    goal: HifzGoalView,
    quiet: Boolean,
) {
    HifzCard {
        Text(
            when {
                goal.tonight.isNotEmpty() -> {
                    stringResource(Res.string.hifz_tonight, pagesText(goal.tonight))
                }

                goal.daysLeft <= 0 -> {
                    stringResource(Res.string.hifz_goal_exam_today)
                }

                goal.goal.kind == HifzGoalKind.EXAM -> {
                    stringResource(
                        Res.string.hifz_goal_exam,
                        counted(goal.daysLeft, DayForms),
                    )
                }

                else -> {
                    stringResource(Res.string.hifz_goal_taraweeh, counted(goal.daysLeft, DayForms))
                }
            },
            style = MaterialTheme.typography.titleMedium,
        )
        if (goal.daysLeft <= 0 || quiet) return@HifzCard
        val left =
            stringResource(
                Res.string.hifz_goal_left,
                counted(goal.pagesLeft, PageForms),
                counted(goal.linesADay, LineForms),
            )
        val late = stringResource(Res.string.hifz_goal_late)
        Text(
            when {
                goal.pagesLeft == 0 -> stringResource(Res.string.hifz_goal_ready)
                goal.onTime -> left
                else -> "$left $late"
            },
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

private fun pagesText(pages: List<Int>): String {
    val first = pages.first().toArabicIndicDigits()
    return if (pages.size == 1) first else "$first–${pages.last().toArabicIndicDigits()}"
}
