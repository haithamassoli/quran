package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdAhead
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.after
import com.haithamassoli.aywabayan.core.wird.khatmaAhead
import com.haithamassoli.aywabayan.core.wird.nextRamadan
import com.haithamassoli.aywabayan.ui.designsystem.components.FirstDay
import com.haithamassoli.aywabayan.ui.designsystem.components.FirstDays
import com.haithamassoli.aywabayan.ui.designsystem.components.Hint
import com.haithamassoli.aywabayan.ui.designsystem.components.Quiet
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundGroup
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsChoicesRow
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.hifz.DayForms
import com.haithamassoli.aywabayan.ui.hifz.NumberRow
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.hifz.juzName
import com.haithamassoli.aywabayan.ui.hifz.surahName
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_a_day
import com.haithamassoli.aywabayan.ui.resources.wird_ahead_ayah
import com.haithamassoli.aywabayan.ui.resources.wird_ahead_ayahs
import com.haithamassoli.aywabayan.ui.resources.wird_ahead_page
import com.haithamassoli.aywabayan.ui.resources.wird_ahead_pages
import com.haithamassoli.aywabayan.ui.resources.wird_ahead_surahs
import com.haithamassoli.aywabayan.ui.resources.wird_fact_amount
import com.haithamassoli.aywabayan.ui.resources.wird_in_day
import com.haithamassoli.aywabayan.ui.resources.wird_in_day_about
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
import com.haithamassoli.aywabayan.ui.resources.wird_missed_by_date
import com.haithamassoli.aywabayan.ui.resources.wird_missed_by_rate
import com.haithamassoli.aywabayan.ui.resources.wird_scope
import com.haithamassoli.aywabayan.ui.resources.wird_scope_from
import com.haithamassoli.aywabayan.ui.resources.wird_scope_juz
import com.haithamassoli.aywabayan.ui.resources.wird_scope_surahs
import com.haithamassoli.aywabayan.ui.resources.wird_scope_to
import com.haithamassoli.aywabayan.ui.resources.wird_scope_whole
import org.jetbrains.compose.resources.stringResource

/** A day to finish the khatma by, or so much a day, and what a day that is missed does to it. */
@Composable
internal fun KhatmaAmount(
    now: WirdShown,
    draft: KhatmaDraft,
    change: (KhatmaDraft) -> Unit,
) {
    RoundGroup {
        SettingsChoicesRow(
            stringResource(Res.string.wird_khatma_plan),
            listOf(stringResource(Res.string.wird_khatma_by_date), stringResource(Res.string.wird_khatma_by_rate)),
            if (draft.dated) 0 else 1,
            { change(draft.copy(dated = it == 0)) },
            ListItemDefaults.shapes(),
        )
        if (draft.dated) Dates(now.today, draft, draft.waits(now), change) else Units(draft, change)
    }
    if (!draft.dated) Portion(draft, change)
    // As the core has it: `portion` of `WirdKhatmas.kt`.
    Quiet(stringResource(if (draft.dated) Res.string.wird_missed_by_date else Res.string.wird_missed_by_rate))
}

/** What the days are counted in, where the part of the mushaf is long enough for more than pages. */
@Composable
private fun Units(
    draft: KhatmaDraft,
    change: (KhatmaDraft) -> Unit,
) {
    val units = draft.units
    if (units.size == 1) return
    SettingsChoicesRow(
        stringResource(Res.string.wird_fact_amount),
        units.map { stringResource(it.label) },
        units.indexOf(draft.asked.unit),
        { change(draft.countedIn(units[it])) },
        ListItemDefaults.shapes(),
    )
}

@Composable
private fun Portion(
    draft: KhatmaDraft,
    change: (KhatmaDraft) -> Unit,
) {
    val portion = draft.asked
    val unit = portion.unit
    WirdStepper(
        portion.count,
        if (unit == KhatmaUnit.PAGES) {
            stringResource(Res.string.wird_in_day)
        } else {
            stringResource(Res.string.wird_in_day_about, counted(portion.pages, formsAfter(pages = true)))
        },
        1..draft.most(unit),
        coarse = false,
        amount = counted(portion.count, unit.forms),
        title = stringResource(Res.string.wird_a_day, stringResource(unit.label)),
    ) { change(draft.copy(portion = KhatmaPortion(unit, it))) }
}

/** «أيامك الأولى» of the khatma that [command] saves. Worked out once for each: stepping changes it at every tap. */
@Composable
internal fun KhatmaDays(
    now: WirdShown,
    command: WirdCommand,
) {
    val today = now.today
    val days = remember(now, command) { khatmaAhead(now.record.after(command, today), today, FIRST_DAYS) }
    FirstDays(days.map { FirstDay(comingDay(it.day, today), it.place(), it.pages()) })
}

/** «البقرة ١٤٢–٢٥٢», «البقرة ٢٥٣ – آل عمران ٩٢». */
@Composable
private fun WirdAhead.place(): String {
    val from = fromAyah.toArabicIndicDigits()
    val to = toAyah.toArabicIndicDigits()
    val surah = surahName(fromSurah)
    return when {
        fromSurah != toSurah -> stringResource(Res.string.wird_ahead_surahs, surah, from, surahName(toSurah), to)

        // The ayah of the debt fills its page.
        fromAyah == toAyah -> stringResource(Res.string.wird_ahead_ayah, surah, from)

        else -> stringResource(Res.string.wird_ahead_ayahs, surah, from, to)
    }
}

/** «ص ١–١٠», and «١٠ صفحات» when some between the two were read already: the range would ask for them again. */
@Composable
private fun WirdAhead.pages(): String =
    when {
        first == last -> stringResource(Res.string.wird_ahead_page, first.toArabicIndicDigits())
        pages <= last - first -> counted(pages, PageForms)
        else -> stringResource(Res.string.wird_ahead_pages, first.toArabicIndicDigits(), last.toArabicIndicDigits())
    }

/** What it is of, the mushaf or a part of it, on which days, and the page it goes on from. */
@Composable
internal fun KhatmaPart(
    now: WirdShown,
    draft: KhatmaDraft,
    change: (KhatmaDraft) -> Unit,
) {
    val khatma = now.record.khatma
    RoundGroup {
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
private const val FIRST_DAYS = 3
