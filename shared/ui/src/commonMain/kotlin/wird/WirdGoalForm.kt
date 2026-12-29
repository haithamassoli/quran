package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdUnit
import com.haithamassoli.aywabayan.core.wird.wirdWeek
import com.haithamassoli.aywabayan.ui.designsystem.Unfolding
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.Quiet
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundGroup
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.hifz.DayForms
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.WeekFromSaturday
import com.haithamassoli.aywabayan.ui.hifz.WeekdayNames
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_a_day
import com.haithamassoli.aywabayan.ui.resources.wird_by_weekday
import com.haithamassoli.aywabayan.ui.resources.wird_by_weekday_hint
import com.haithamassoli.aywabayan.ui.resources.wird_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_open
import com.haithamassoli.aywabayan.ui.resources.wird_open_hint
import com.haithamassoli.aywabayan.ui.resources.wird_open_hint_tafsir
import com.haithamassoli.aywabayan.ui.resources.wird_pages
import com.haithamassoli.aywabayan.ui.resources.wird_rest_short
import com.haithamassoli.aywabayan.ui.resources.wird_short_pages
import com.haithamassoli.aywabayan.ui.resources.wird_week_khatma
import com.haithamassoli.aywabayan.ui.resources.wird_week_sum
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** The amount of the reading or of the tafsir, while it is the same every day. */
@Composable
internal fun GoalAmount(
    kind: WirdKind,
    draft: GoalDraft,
    change: (GoalDraft) -> Unit,
) {
    // The tafsir has no pages of its own to count.
    val units = WirdUnit.entries - if (kind == WirdKind.TAFSIR) setOf(WirdUnit.PAGES) else emptySet()
    ConnectedChoices(
        units.map { stringResource(it.label) },
        units.indexOf(draft.unit),
        { change(draft.of(units[it], kind)) },
    )
    if (draft.unit == WirdUnit.OPEN) {
        Quiet(
            stringResource(
                if (kind == WirdKind.TAFSIR) Res.string.wird_open_hint_tafsir else Res.string.wird_open_hint,
            ),
        )
    } else {
        Unfolding(!draft.each) {
            val pages = draft.unit == WirdUnit.PAGES
            val usual = draft.amounts.max().coerceAtLeast(1)
            WirdStepper(
                usual,
                stringResource(Res.string.wird_a_day, unitText(usual, pages)),
                1..draft.most,
                coarse = !pages,
            ) { amount -> change(draft.copy(amounts = List(DAYS_IN_WEEK) { amount })) }
        }
    }
}

private val GoalDraft.most: Int get() = if (unit == WirdUnit.PAGES) Mushaf.PAGE_COUNT else MOST_MINUTES

private val WirdUnit.label: StringResource
    get() =
        when (this) {
            WirdUnit.MINUTES -> Res.string.wird_minutes
            WirdUnit.PAGES -> Res.string.wird_pages
            WirdUnit.OPEN -> Res.string.wird_open
        }

/** Each day its own amount, for who asks for it. */
@Composable
internal fun GoalDays(
    draft: GoalDraft,
    change: (GoalDraft) -> Unit,
) {
    if (draft.unit == WirdUnit.OPEN) return
    val pages = draft.unit == WirdUnit.PAGES
    RoundGroup {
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
        RoundCard {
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
                    0..draft.most,
                    coarse = !pages,
                ) { next -> change(draft.copy(amounts = draft.amounts.toMutableList().also { it[day] = next })) }
            }
        }
    }
}

/** «٣ س و١٥ د في الأسبوع، ختمة كل ٦ أسابيع تقريبًا», at the reader's own pace. */
@Composable
internal fun weekText(
    now: WirdShown,
    kind: WirdKind,
    draft: GoalDraft,
): String? {
    if (draft.unit == WirdUnit.OPEN) return null
    val week = remember(now, draft) { wirdWeek(now.record, draft.unit, draft.amounts, now.today) }
    val sum = if (draft.unit == WirdUnit.PAGES) counted(week.pages, PageForms) else timeText(week.minutes)
    val days = week.khatma?.takeIf { kind == WirdKind.READING && it < DAYS_IN_YEAR }
    val each =
        when {
            days == null -> null
            days < DAYS_IN_WEEK * 2 -> counted(days, DayForms)
            else -> counted((days / DAYS_IN_WEEK.toDouble()).roundToInt(), WeekForms)
        }
    return if (each == null) {
        stringResource(Res.string.wird_week_sum, sum)
    } else {
        stringResource(Res.string.wird_week_khatma, sum, each)
    }
}

private const val DAYS_IN_YEAR = 366
