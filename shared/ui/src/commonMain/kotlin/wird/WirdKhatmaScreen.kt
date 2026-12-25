package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKhatma
import com.haithamassoli.aywabayan.core.wird.WirdKhatmaPlan
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.after
import com.haithamassoli.aywabayan.core.wird.goalOn
import com.haithamassoli.aywabayan.core.wird.khatmaView
import com.haithamassoli.aywabayan.core.wird.nextRamadan
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.hifz.DayForms
import com.haithamassoli.aywabayan.ui.hifz.HifzGroup
import com.haithamassoli.aywabayan.ui.hifz.HifzScaffold
import com.haithamassoli.aywabayan.ui.hifz.NumberRow
import com.haithamassoli.aywabayan.ui.hifz.PrimaryButton
import com.haithamassoli.aywabayan.ui.hifz.Quiet
import com.haithamassoli.aywabayan.ui.hifz.Weekdays
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_a_day
import com.haithamassoli.aywabayan.ui.resources.wird_edit_khatma
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_at
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_by
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_by_date
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_by_rate
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_days
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_in
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_month
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_ramadan
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_ramadan_hint
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_two_months
import com.haithamassoli.aywabayan.ui.resources.wird_save
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** The plan of a khatma while the reader makes it or changes it. */
@Serializable
private data class KhatmaDraft(
    /** By a day, or by pages a day. */
    val dated: Boolean,
    val end: Int,
    val rate: Int,
    val weekdays: Set<Int>,
    /** Begins with Ramadan. */
    val ramadan: Boolean,
    /** The page the reader is at. */
    val at: Int,
) {
    val plan get() = WirdKhatmaPlan(end.takeIf { dated }, rate, weekdays)
}

/** «ورد الختمة»: a day to finish by, or so many pages a day, and the page the reader is at. */
@Composable
internal fun WirdKhatmaScreen(
    back: () -> Unit,
    viewModel: WirdViewModel = koinViewModel(),
) {
    val now = viewModel.state.collectAsStateWithLifecycle().value
    if (now == null) {
        HifzScaffold(stringResource(Res.string.wird_edit_khatma), back) {}
        return
    }
    // The one under way is changed; after a finished one, another begins.
    val current = now.record.khatma?.takeIf { it.finished == null }
    var draft by rememberSerializable { mutableStateOf(draftOf(now, current)) }
    val command =
        if (current == null) {
            WirdCommand.Khatma(draft.plan, draft.begins(now.today), draft.at)
        } else {
            WirdCommand.Plan(draft.plan, draft.at.takeIf { it != current.next }, draft.begins(now.today))
        }
    HifzScaffold(
        stringResource(Res.string.wird_edit_khatma),
        back,
        foot = {
            Outcome(now, command)
            PrimaryButton(stringResource(Res.string.wird_save), { viewModel.send(command, back) })
        },
    ) {
        ConnectedChoices(
            listOf(stringResource(Res.string.wird_khatma_by_date), stringResource(Res.string.wird_khatma_by_rate)),
            if (draft.dated) 0 else 1,
            { draft = draft.copy(dated = it == 0) },
        )
        if (draft.dated) {
            Dates(now, draft, new = current == null || current.from > now.today) { draft = it }
        } else {
            WirdStepper(
                draft.rate,
                stringResource(Res.string.wird_a_day, unitText(draft.rate, pages = true)),
                1..Mushaf.PAGE_COUNT,
                coarse = false,
            ) { draft = draft.copy(rate = it) }
        }
        HifzGroup {
            SegmentedListItem(
                shapes = ListItemDefaults.shapes(),
                colors = settingsItemColors(),
                supportingContent = { Weekdays(draft.weekdays) { draft = draft.copy(weekdays = it) } },
            ) { Text(stringResource(Res.string.wird_khatma_days)) }
            NumberRow(
                stringResource(Res.string.wird_khatma_at),
                draft.at,
                Mushaf.PAGE_COUNT,
                ListItemDefaults.shapes(),
            ) { draft = draft.copy(at = it) }
        }
        if (current != null) EndWird(WirdKind.KHATMA) { viewModel.send(WirdCommand.End(WirdKind.KHATMA), back) }
    }
}

private fun draftOf(
    now: WirdShown,
    khatma: WirdKhatma?,
): KhatmaDraft {
    val days =
        now.record
            .goalOn(WirdKind.KHATMA, maxOf(now.today, khatma?.from ?: 0))
            ?.amounts
            .orEmpty()
    return KhatmaDraft(
        dated = khatma == null || khatma.end != null,
        end = khatma?.end ?: (now.today + DAYS_IN_MONTH - 1),
        rate = khatma?.rate ?: PAGES_IN_JUZ,
        weekdays =
            days.indices
                .filter { days[it] > 0 }
                .ifEmpty { (0 until DAYS_IN_WEEK).toList() }
                .toSet(),
        ramadan = khatma != null && khatma.from > now.today && khatma.end == nextRamadan(now.today).last,
        at = khatma?.next ?: 1,
    )
}

/** The first of Ramadan, or today when that has passed. */
private fun KhatmaDraft.begins(today: Int): Int =
    if (dated &&
        ramadan
    ) {
        maxOf(today, nextRamadan(today).first)
    } else {
        today
    }

@Composable
private fun Dates(
    now: WirdShown,
    draft: KhatmaDraft,
    new: Boolean,
    change: (KhatmaDraft) -> Unit,
) {
    val today = now.today
    val ramadan = remember(today) { nextRamadan(today) }
    val days = draft.end - today + 1
    ConnectedChoices(
        listOf(
            stringResource(Res.string.wird_khatma_month),
            stringResource(Res.string.wird_khatma_two_months),
            stringResource(Res.string.wird_khatma_ramadan),
        ),
        when {
            draft.end == ramadan.last -> 2
            days == DAYS_IN_MONTH -> 0
            days == DAYS_IN_MONTH * 2 -> 1
            else -> -1
        },
        { index ->
            change(
                if (index == 2) {
                    draft.copy(end = ramadan.last, ramadan = new)
                } else {
                    draft.copy(end = today + DAYS_IN_MONTH * (index + 1) - 1, ramadan = false)
                },
            )
        },
    )
    if (draft.ramadan && ramadan.first > today) {
        val from = dateText(ramadan.first, today)
        Quiet(stringResource(Res.string.wird_khatma_ramadan_hint, from, dateText(ramadan.last, today)))
        return
    }
    HifzGroup {
        NumberRow(
            stringResource(Res.string.wird_khatma_in),
            days.coerceAtLeast(1),
            FARTHEST_END,
            ListItemDefaults.shapes(),
            { counted(it, DayForms) },
        ) { change(draft.copy(end = today + it - 1, ramadan = false)) }
    }
}

/** «تختم ٢٣ يناير، نحو ٢٠ صفحة في اليوم»: the plan as the record would have it. */
@Composable
private fun Outcome(
    now: WirdShown,
    command: WirdCommand,
) {
    val after = remember(now, command) { now.record.after(command, now.today) }
    val rate = after.khatma?.rate ?: return
    val end = after.khatma?.end ?: khatmaView(after, now.today)?.expected ?: return
    Quiet(
        stringResource(
            Res.string.wird_khatma_by,
            dateText(end, now.today),
            counted(rate, formsAfter(pages = true)),
        ),
    )
}

private const val PAGES_IN_JUZ = 20
private const val FARTHEST_END = 999
