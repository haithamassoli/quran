package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdGoal
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdUnit
import com.haithamassoli.aywabayan.core.wird.goalOn
import com.haithamassoli.aywabayan.core.wird.wirdWeek
import com.haithamassoli.aywabayan.ui.designsystem.Unfolding
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.hifz.ConfirmDialog
import com.haithamassoli.aywabayan.ui.hifz.DayForms
import com.haithamassoli.aywabayan.ui.hifz.HifzCard
import com.haithamassoli.aywabayan.ui.hifz.HifzGroup
import com.haithamassoli.aywabayan.ui.hifz.HifzRow
import com.haithamassoli.aywabayan.ui.hifz.HifzScaffold
import com.haithamassoli.aywabayan.ui.hifz.IconTile
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.PrimaryButton
import com.haithamassoli.aywabayan.ui.hifz.Quiet
import com.haithamassoli.aywabayan.ui.hifz.WeekFromSaturday
import com.haithamassoli.aywabayan.ui.hifz.WeekdayNames
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.hifz.joinedShape
import com.haithamassoli.aywabayan.ui.navigation.WirdGoalRoute
import com.haithamassoli.aywabayan.ui.navigation.WirdKhatmaRoute
import com.haithamassoli.aywabayan.ui.reader.SectionTitle
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.saved_cancel
import com.haithamassoli.aywabayan.ui.resources.wird_a_day
import com.haithamassoli.aywabayan.ui.resources.wird_add_more
import com.haithamassoli.aywabayan.ui.resources.wird_by_weekday
import com.haithamassoli.aywabayan.ui.resources.wird_by_weekday_hint
import com.haithamassoli.aywabayan.ui.resources.wird_edit
import com.haithamassoli.aywabayan.ui.resources.wird_edit_reading
import com.haithamassoli.aywabayan.ui.resources.wird_edit_tafsir
import com.haithamassoli.aywabayan.ui.resources.wird_end
import com.haithamassoli.aywabayan.ui.resources.wird_end_hint
import com.haithamassoli.aywabayan.ui.resources.wird_end_khatma
import com.haithamassoli.aywabayan.ui.resources.wird_end_yes
import com.haithamassoli.aywabayan.ui.resources.wird_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_minutes_a_day
import com.haithamassoli.aywabayan.ui.resources.wird_open
import com.haithamassoli.aywabayan.ui.resources.wird_open_hint
import com.haithamassoli.aywabayan.ui.resources.wird_open_hint_tafsir
import com.haithamassoli.aywabayan.ui.resources.wird_pages
import com.haithamassoli.aywabayan.ui.resources.wird_pages_a_day
import com.haithamassoli.aywabayan.ui.resources.wird_progress_of
import com.haithamassoli.aywabayan.ui.resources.wird_reminder_title
import com.haithamassoli.aywabayan.ui.resources.wird_rest_short
import com.haithamassoli.aywabayan.ui.resources.wird_save
import com.haithamassoli.aywabayan.ui.resources.wird_short_pages
import com.haithamassoli.aywabayan.ui.resources.wird_week_khatma
import com.haithamassoli.aywabayan.ui.resources.wird_week_sum
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt

/** «تعديل الأوراد»: the wirds there are, those to add and their one reminder. */
@Composable
internal fun WirdPlansScreen(
    doors: WirdDoors,
    viewModel: WirdViewModel = koinViewModel(),
) {
    val now = viewModel.state.collectAsStateWithLifecycle().value
    HifzScaffold(stringResource(Res.string.wird_edit), doors.back) {
        if (now == null) return@HifzScaffold
        val set = now.kinds.filter { it != WirdKind.KHATMA || now.khatma?.finished == null }
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            set.forEachIndexed { index, kind ->
                HifzRow(
                    stringResource(kind.label),
                    now.asks(kind),
                    onClick = { doors.open(if (kind == WirdKind.KHATMA) WirdKhatmaRoute else WirdGoalRoute(kind)) },
                    shape = joinedShape(index, set.size),
                    leading = { IconTile(kind.icon, mirrored = kind == WirdKind.TAFSIR) },
                )
            }
        }
        val missing = WirdKind.entries - set.toSet()
        if (missing.isNotEmpty() || now.hifz == null) {
            SectionTitle(Res.string.wird_add_more)
            WirdChoices(now, missing, { viewModel.send(it) }, doors)
        }
        SectionTitle(Res.string.wird_reminder_title)
        WirdReminderRows()
    }
}

/** What a wird asks of a week, in a line: «١٥ دقيقة في اليوم», «٣ س و١٥ د في الأسبوع». */
@Composable
private fun WirdShown.asks(kind: WirdKind): String? {
    val goal = record.goalOn(kind, today)
    val khatma = khatma
    return when {
        kind == WirdKind.KHATMA && khatma != null -> {
            stringResource(
                Res.string.wird_progress_of,
                khatma.read.toArabicIndicDigits(),
                counted(khatma.pages, formsAfter(pages = true)),
            )
        }

        goal == null -> {
            null
        }

        goal.unit == WirdUnit.OPEN -> {
            stringResource(Res.string.wird_open)
        }

        goal.amounts.toSet().size == 1 -> {
            stringResource(
                Res.string.wird_a_day,
                counted(goal.amounts.first(), formsOf(goal.unit == WirdUnit.PAGES)),
            )
        }

        goal.unit == WirdUnit.PAGES -> {
            stringResource(Res.string.wird_week_sum, counted(goal.amounts.sum(), PageForms))
        }

        else -> {
            stringResource(Res.string.wird_week_sum, timeText(goal.amounts.sum()))
        }
    }
}

/** What the reader is changing, until it is saved. */
@Serializable
private data class GoalDraft(
    val unit: WirdUnit,
    /** By weekday, from Sunday. */
    val amounts: List<Int>,
    val each: Boolean,
)

/** The amount of the reading or of the tafsir, the same every day or each day its own. */
@Composable
internal fun WirdGoalScreen(
    kind: WirdKind,
    back: () -> Unit,
    viewModel: WirdViewModel = koinViewModel(),
) {
    val now = viewModel.state.collectAsStateWithLifecycle().value
    val title = if (kind == WirdKind.TAFSIR) Res.string.wird_edit_tafsir else Res.string.wird_edit_reading
    if (now == null) {
        HifzScaffold(stringResource(title), back) {}
        return
    }
    val goal = now.record.goalOn(kind, now.today)
    var draft by rememberSerializable { mutableStateOf(draftOf(goal, kind)) }
    HifzScaffold(
        stringResource(title),
        back,
        foot = {
            Estimate(now, kind, draft)
            PrimaryButton(
                stringResource(Res.string.wird_save),
                { viewModel.send(WirdCommand.Goal(kind, draft.unit, draft.amounts), back) },
                // Seven days of rest are no wird: that is what ending it is for.
                enabled = draft.unit == WirdUnit.OPEN || draft.amounts.any { it > 0 },
            )
        },
    ) {
        // The tafsir has no pages of its own to count.
        val units = WirdUnit.entries - if (kind == WirdKind.TAFSIR) setOf(WirdUnit.PAGES) else emptySet()
        ConnectedChoices(
            units.map { stringResource(it.label) },
            units.indexOf(draft.unit),
            { draft = draft.of(units[it]) },
        )
        if (draft.unit == WirdUnit.OPEN) {
            Quiet(
                stringResource(
                    if (kind == WirdKind.TAFSIR) Res.string.wird_open_hint_tafsir else Res.string.wird_open_hint,
                ),
            )
        } else {
            Amounts(draft) { draft = it }
        }
        if (goal != null) EndWird(kind) { viewModel.send(WirdCommand.End(kind), back) }
    }
}

private fun draftOf(
    goal: WirdGoal?,
    kind: WirdKind,
): GoalDraft {
    val usual = if (kind == WirdKind.TAFSIR) TAFSIR_MINUTES else READING_MINUTES
    val amounts = goal?.amounts?.takeIf { it.size == DAYS_IN_WEEK } ?: List(DAYS_IN_WEEK) { usual }
    return GoalDraft(goal?.unit ?: WirdUnit.MINUTES, amounts, each = amounts.toSet().size > 1)
}

/** Another unit begins with its own usual amount: 60 minutes on a Friday are not 60 pages. */
private fun GoalDraft.of(next: WirdUnit): GoalDraft =
    when {
        next == unit || next == WirdUnit.OPEN -> copy(unit = next)
        next == WirdUnit.PAGES -> GoalDraft(next, List(DAYS_IN_WEEK) { USUAL_PAGES }, each = false)
        else -> GoalDraft(next, List(DAYS_IN_WEEK) { READING_MINUTES }, each = false)
    }

private val WirdUnit.label: StringResource
    get() =
        when (this) {
            WirdUnit.MINUTES -> Res.string.wird_minutes
            WirdUnit.PAGES -> Res.string.wird_pages
            WirdUnit.OPEN -> Res.string.wird_open
        }

@Composable
private fun Amounts(
    draft: GoalDraft,
    change: (GoalDraft) -> Unit,
) {
    val pages = draft.unit == WirdUnit.PAGES
    val most = if (pages) Mushaf.PAGE_COUNT else MOST_MINUTES
    Unfolding(!draft.each) {
        WirdStepper(
            draft.amounts.max().coerceAtLeast(1),
            stringResource(if (pages) Res.string.wird_pages_a_day else Res.string.wird_minutes_a_day),
            1..most,
            coarse = !pages,
        ) { amount -> change(draft.copy(amounts = List(DAYS_IN_WEEK) { amount })) }
    }
    HifzGroup {
        SettingsSwitchRow(
            stringResource(Res.string.wird_by_weekday),
            stringResource(Res.string.wird_by_weekday_hint),
            draft.each,
            { each ->
                // Back to one amount, which is the one most days have.
                val usual =
                    draft.amounts
                        .filter { it > 0 }
                        .groupingBy { it }
                        .eachCount()
                        .maxByOrNull { it.value }
                        ?.key ?: 1
                change(draft.copy(each = each, amounts = if (each) draft.amounts else List(DAYS_IN_WEEK) { usual }))
            },
        )
    }
    Unfolding(draft.each) {
        HifzCard {
            for (day in WeekFromSaturday) {
                val amount = draft.amounts[day]
                WirdSmallStepper(
                    stringResource(WeekdayNames[day]),
                    amount,
                    when {
                        amount == 0 -> stringResource(Res.string.wird_rest_short)
                        pages -> stringResource(Res.string.wird_short_pages, amount.toArabicIndicDigits())
                        else -> timeText(amount)
                    },
                    0..most,
                    coarse = !pages,
                ) { next -> change(draft.copy(amounts = draft.amounts.toMutableList().also { it[day] = next })) }
            }
        }
    }
}

/** «٣ س و١٥ د في الأسبوع، ختمة كل ٦ أسابيع تقريبًا», at the reader's own pace. */
@Composable
private fun Estimate(
    now: WirdShown,
    kind: WirdKind,
    draft: GoalDraft,
) {
    if (draft.unit == WirdUnit.OPEN) return
    val week = remember(now, draft) { wirdWeek(now.record, draft.unit, draft.amounts, now.today) }
    val sum = if (draft.unit == WirdUnit.PAGES) counted(week.pages, PageForms) else timeText(week.minutes)
    val days = week.khatma?.takeIf { kind == WirdKind.READING && it < DAYS_IN_YEAR }
    val each =
        when {
            days == null -> null
            days < DAYS_IN_WEEK * 2 -> counted(days, DayForms)
            else -> counted((days / DAYS_IN_WEEK.toDouble()).roundToInt(), WeekForms)
        }
    Quiet(
        if (each == null) {
            stringResource(Res.string.wird_week_sum, sum)
        } else {
            stringResource(Res.string.wird_week_khatma, sum, each)
        },
    )
}

/** Gives the wird up, after a question: it cannot be taken back with its place. */
@Composable
internal fun EndWird(
    kind: WirdKind,
    end: () -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    TextButton(
        onClick = { asking = true },
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.padding(top = 8.dp),
    ) { Text(stringResource(Res.string.wird_end)) }
    if (asking) {
        ConfirmDialog(
            stringResource(Res.string.wird_end),
            stringResource(if (kind == WirdKind.KHATMA) Res.string.wird_end_khatma else Res.string.wird_end_hint),
            stringResource(Res.string.wird_end_yes),
            stringResource(Res.string.saved_cancel),
            { asking = false },
            {
                asking = false
                end()
            },
        )
    }
}

private const val USUAL_PAGES = 4
private const val DAYS_IN_YEAR = 366
