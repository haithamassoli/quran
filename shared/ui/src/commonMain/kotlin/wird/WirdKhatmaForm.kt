package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.haithamassoli.aywabayan.core.wird.nextRamadan
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsChoicesRow
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.hifz.DayForms
import com.haithamassoli.aywabayan.ui.hifz.HifzGroup
import com.haithamassoli.aywabayan.ui.hifz.Hint
import com.haithamassoli.aywabayan.ui.hifz.NumberRow
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.hifz.juzName
import com.haithamassoli.aywabayan.ui.hifz.surahName
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_a_day
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_at
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_by_date
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_by_rate
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_days
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_in
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_length
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_month
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_plan
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_ramadan
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_ramadan_hint
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_two_months
import com.haithamassoli.aywabayan.ui.resources.wird_scope
import com.haithamassoli.aywabayan.ui.resources.wird_scope_from
import com.haithamassoli.aywabayan.ui.resources.wird_scope_juz
import com.haithamassoli.aywabayan.ui.resources.wird_scope_surahs
import com.haithamassoli.aywabayan.ui.resources.wird_scope_to
import com.haithamassoli.aywabayan.ui.resources.wird_scope_whole
import org.jetbrains.compose.resources.stringResource

/** A day to finish the khatma by, or so many pages a day. */
@Composable
internal fun KhatmaAmount(
    now: WirdShown,
    draft: KhatmaDraft,
    change: (KhatmaDraft) -> Unit,
) {
    HifzGroup {
        SettingsChoicesRow(
            stringResource(Res.string.wird_khatma_plan),
            listOf(stringResource(Res.string.wird_khatma_by_date), stringResource(Res.string.wird_khatma_by_rate)),
            if (draft.dated) 0 else 1,
            { change(draft.copy(dated = it == 0)) },
            ListItemDefaults.shapes(),
        )
        if (draft.dated) Dates(now.today, draft, draft.waits(now), change)
    }
    if (!draft.dated) {
        val most = draft.last - draft.first + 1
        val rate = draft.rate.coerceAtMost(most)
        WirdStepper(
            rate,
            stringResource(Res.string.wird_a_day, unitText(rate, pages = true)),
            1..most,
            coarse = false,
        ) { change(draft.copy(rate = it)) }
    }
}

/** What it is of, the mushaf or a part of it, on which days, and the page it goes on from. */
@Composable
internal fun KhatmaPart(
    now: WirdShown,
    draft: KhatmaDraft,
    change: (KhatmaDraft) -> Unit,
) {
    val khatma = now.record.khatma
    HifzGroup {
        SettingsChoicesRow(
            stringResource(Res.string.wird_scope),
            listOf(
                stringResource(Res.string.wird_scope_whole),
                stringResource(Res.string.wird_scope_juz),
                stringResource(Res.string.wird_scope_surahs),
            ),
            draft.scope.ordinal,
            { change(draft.startOf(KhatmaScope.entries[it])) },
            ListItemDefaults.shapes(),
        )
        if (draft.scope != KhatmaScope.WHOLE) Ends(draft, change)
        DaysRow(Res.string.wird_khatma_days, draft.weekdays) { change(draft.copy(weekdays = it)) }
        NumberRow(stringResource(Res.string.wird_khatma_at), draft.page(khatma), draft.last) {
            change(draft.copy(at = it.coerceAtLeast(draft.first)))
        }
    }
}

/** The first and the last juz or surah. */
@Composable
private fun Ends(
    draft: KhatmaDraft,
    change: (KhatmaDraft) -> Unit,
) {
    val scope = draft.scope
    val label: @Composable (Int) -> String = { if (scope == KhatmaScope.JUZ) juzName(it) else surahName(it) }
    ChoiceRow(Res.string.wird_scope_from, draft.from, 1..scope.count, label) {
        change(draft.over(scope, it, maxOf(it, draft.to)))
    }
    ChoiceRow(Res.string.wird_scope_to, draft.to, draft.from..scope.count, label) {
        change(draft.over(scope, draft.from, it))
    }
}

/** The day to finish by: the usual ones, or any number of days. */
@Composable
private fun Dates(
    today: Int,
    draft: KhatmaDraft,
    waits: Boolean,
    change: (KhatmaDraft) -> Unit,
) {
    val ramadan = remember(today) { nextRamadan(today) }
    val days = draft.end - today + 1
    SettingsChoicesRow(
        stringResource(Res.string.wird_khatma_in),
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
                    draft.copy(end = ramadan.last, ramadan = true)
                } else {
                    draft.copy(end = today + DAYS_IN_MONTH * (index + 1) - 1, ramadan = false)
                },
            )
        },
        ListItemDefaults.shapes(),
    )
    if (waits) {
        SegmentedListItem(shapes = ListItemDefaults.shapes(), colors = settingsItemColors()) {
            val from = dateText(ramadan.first, today)
            Hint(stringResource(Res.string.wird_khatma_ramadan_hint, from, dateText(ramadan.last, today)))
        }
    } else {
        NumberRow(
            stringResource(Res.string.wird_khatma_length),
            days.coerceAtLeast(1),
            FARTHEST_END,
            { counted(it, DayForms) },
        ) { change(draft.copy(end = today + it - 1, ramadan = false)) }
    }
}

private const val FARTHEST_END = 999
