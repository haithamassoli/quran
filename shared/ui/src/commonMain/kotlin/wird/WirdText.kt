package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.hifz.HifzToday
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.ui.designsystem.ArabicCount
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.arabicCount
import com.haithamassoli.aywabayan.ui.hifz.MinuteForms
import com.haithamassoli.aywabayan.ui.hifz.MinuteFormsAfter
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_pages_few
import com.haithamassoli.aywabayan.ui.resources.hifz_pages_many
import com.haithamassoli.aywabayan.ui.resources.hifz_pages_one
import com.haithamassoli.aywabayan.ui.resources.wird_ahzab_few
import com.haithamassoli.aywabayan.ui.resources.wird_ahzab_many
import com.haithamassoli.aywabayan.ui.resources.wird_ahzab_one
import com.haithamassoli.aywabayan.ui.resources.wird_ahzab_other
import com.haithamassoli.aywabayan.ui.resources.wird_ahzab_two
import com.haithamassoli.aywabayan.ui.resources.wird_done
import com.haithamassoli.aywabayan.ui.resources.wird_due
import com.haithamassoli.aywabayan.ui.resources.wird_hifz_done
import com.haithamassoli.aywabayan.ui.resources.wird_hifz_left
import com.haithamassoli.aywabayan.ui.resources.wird_hifz_open
import com.haithamassoli.aywabayan.ui.resources.wird_khatmas_few
import com.haithamassoli.aywabayan.ui.resources.wird_khatmas_many
import com.haithamassoli.aywabayan.ui.resources.wird_khatmas_one
import com.haithamassoli.aywabayan.ui.resources.wird_khatmas_two
import com.haithamassoli.aywabayan.ui.resources.wird_left_few
import com.haithamassoli.aywabayan.ui.resources.wird_left_many
import com.haithamassoli.aywabayan.ui.resources.wird_left_one
import com.haithamassoli.aywabayan.ui.resources.wird_left_two
import com.haithamassoli.aywabayan.ui.resources.wird_legend_done
import com.haithamassoli.aywabayan.ui.resources.wird_legend_missed
import com.haithamassoli.aywabayan.ui.resources.wird_legend_part
import com.haithamassoli.aywabayan.ui.resources.wird_minute
import com.haithamassoli.aywabayan.ui.resources.wird_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_not_begun
import com.haithamassoli.aywabayan.ui.resources.wird_not_begun_of
import com.haithamassoli.aywabayan.ui.resources.wird_of_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_open
import com.haithamassoli.aywabayan.ui.resources.wird_open_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_open_pages
import com.haithamassoli.aywabayan.ui.resources.wird_page
import com.haithamassoli.aywabayan.ui.resources.wird_pages
import com.haithamassoli.aywabayan.ui.resources.wird_pages_two_after
import com.haithamassoli.aywabayan.ui.resources.wird_pause
import com.haithamassoli.aywabayan.ui.resources.wird_progress_of
import com.haithamassoli.aywabayan.ui.resources.wird_quarters_few
import com.haithamassoli.aywabayan.ui.resources.wird_quarters_many
import com.haithamassoli.aywabayan.ui.resources.wird_quarters_one
import com.haithamassoli.aywabayan.ui.resources.wird_quarters_other
import com.haithamassoli.aywabayan.ui.resources.wird_quarters_two
import com.haithamassoli.aywabayan.ui.resources.wird_rest
import com.haithamassoli.aywabayan.ui.resources.wird_short_hours
import com.haithamassoli.aywabayan.ui.resources.wird_short_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_short_time
import com.haithamassoli.aywabayan.ui.resources.wird_weeks_few
import com.haithamassoli.aywabayan.ui.resources.wird_weeks_many
import com.haithamassoli.aywabayan.ui.resources.wird_weeks_one
import com.haithamassoli.aywabayan.ui.resources.wird_weeks_other
import com.haithamassoli.aywabayan.ui.resources.wird_weeks_two
import com.haithamassoli.aywabayan.ui.resources.wird_wirds_few
import com.haithamassoli.aywabayan.ui.resources.wird_wirds_many
import com.haithamassoli.aywabayan.ui.resources.wird_wirds_one
import com.haithamassoli.aywabayan.ui.resources.wird_wirds_other
import com.haithamassoli.aywabayan.ui.resources.wird_wirds_two
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// How «وردي» says amounts and days.

/** [PageForms] after a preposition. */
private val PageFormsAfter =
    CountForms(
        Res.string.hifz_pages_one,
        Res.string.wird_pages_two_after,
        Res.string.hifz_pages_few,
        Res.string.hifz_pages_many,
    )

internal val WeekForms =
    CountForms(
        Res.string.wird_weeks_one,
        Res.string.wird_weeks_two,
        Res.string.wird_weeks_few,
        Res.string.wird_weeks_many,
        Res.string.wird_weeks_other,
    )

/** Of a hizb. */
internal val QuarterForms =
    CountForms(
        Res.string.wird_quarters_one,
        Res.string.wird_quarters_two,
        Res.string.wird_quarters_few,
        Res.string.wird_quarters_many,
        Res.string.wird_quarters_other,
    )

internal val HizbForms =
    CountForms(
        Res.string.wird_ahzab_one,
        Res.string.wird_ahzab_two,
        Res.string.wird_ahzab_few,
        Res.string.wird_ahzab_many,
        Res.string.wird_ahzab_other,
    )

/** «بقيت ٣ أوراد», what is left of today. */
internal val LeftForms =
    CountForms(
        Res.string.wird_left_one,
        Res.string.wird_left_two,
        Res.string.wird_left_few,
        Res.string.wird_left_many,
    )

/** «٣ أوراد», what a day has. */
internal val WirdForms =
    CountForms(
        Res.string.wird_wirds_one,
        Res.string.wird_wirds_two,
        Res.string.wird_wirds_few,
        Res.string.wird_wirds_many,
        Res.string.wird_wirds_other,
    )

internal val KhatmaForms =
    CountForms(
        Res.string.wird_khatmas_one,
        Res.string.wird_khatmas_two,
        Res.string.wird_khatmas_few,
        Res.string.wird_khatmas_many,
    )

internal fun formsOf(pages: Boolean): CountForms = if (pages) PageForms else MinuteForms

/** After a preposition, where two is «دقيقتين» and «صفحتين». */
internal fun formsAfter(pages: Boolean): CountForms = if (pages) PageFormsAfter else MinuteFormsAfter

/** «١٠ من ١٥ دقيقة», and «لم تبدأ بعد · ١٥ دقيقة» in place of a zero, which nobody reads as a number ([unread]). */
@Composable
internal fun progressText(
    value: Int,
    target: Int,
    pages: Boolean,
): String =
    if (value == 0) {
        stringResource(Res.string.wird_not_begun_of, counted(target, formsOf(pages)))
    } else {
        stringResource(Res.string.wird_progress_of, value.toArabicIndicDigits(), counted(target, formsAfter(pages)))
    }

/** What stands in place of a zero, which in this font is a small dot that nobody reads as a number. */
@Composable
internal fun WirdStand.unread(): String =
    if (state == WirdState.DONE || state == WirdState.REST) detail() else stringResource(Res.string.wird_not_begun)

/** What stands under the number: what it is of, or why it is of nothing. */
@Composable
internal fun WirdStand.detail(): String =
    when (state) {
        WirdState.DONE -> {
            stringResource(Res.string.wird_done)
        }

        WirdState.REST -> {
            stringResource(Res.string.wird_rest)
        }

        WirdState.OPEN -> {
            stringResource(if (pages) Res.string.wird_open_pages else Res.string.wird_open_minutes)
        }

        else -> {
            stringResource(Res.string.wird_of_minutes, counted(target, formsAfter(pages)))
        }
    }

/** How far it is, for a row that names it. */
@Composable
internal fun WirdStand.line(): String =
    when (state) {
        WirdState.DUE, WirdState.PART, WirdState.MISSED -> progressText(value, target, pages)
        WirdState.OPEN if value > 0 -> counted(value, formsOf(pages))
        WirdState.OPEN -> unread()
        else -> detail()
    }

@Composable
internal fun HifzToday.line(quiet: Boolean): String =
    when {
        paused || quiet -> stringResource(Res.string.wird_pause)
        total == 0 -> stringResource(Res.string.wird_rest)
        done == total -> stringResource(Res.string.wird_hifz_done)
        minutes == 0 -> stringResource(Res.string.wird_hifz_open)
        done == 0 -> stringResource(Res.string.wird_not_begun_of, counted(minutes, MinuteForms))
        else -> stringResource(Res.string.wird_hifz_left, counted(minutes, MinuteForms))
    }

/** `null` on a day that asks nothing, before the wird or after today. */
internal val WirdState.said: StringResource?
    get() =
        when (this) {
            WirdState.DONE -> Res.string.wird_legend_done
            WirdState.PART -> Res.string.wird_legend_part
            WirdState.MISSED -> Res.string.wird_legend_missed
            WirdState.PAUSED -> Res.string.wird_pause
            WirdState.DUE -> Res.string.wird_due
            WirdState.OPEN -> Res.string.wird_open
            WirdState.REST -> Res.string.wird_rest
            WirdState.NONE -> null
        }

/** A day and what is said of it, where something is. */
internal fun spoken(
    name: String,
    said: String?,
): String = if (said == null) name else "$name، $said"

/** The noun alone, under a number that is drawn apart from it: «دقائق» after three to ten, «دقيقة» after any other. */
@Composable
internal fun unitText(
    amount: Int,
    pages: Boolean,
): String {
    val few = arabicCount(amount) == ArabicCount.FEW
    return stringResource(
        when {
            pages -> if (few) Res.string.wird_pages else Res.string.wird_page
            else -> if (few) Res.string.wird_minutes else Res.string.wird_minute
        },
    )
}

/** «٤٠ د», «٢ س», «١ س و١٤ د»: where the words of a duration do not fit. */
@Composable
internal fun timeText(minutes: Int): String {
    val hours = minutes / MINUTES_IN_HOUR
    val rest = (minutes % MINUTES_IN_HOUR).toArabicIndicDigits()
    return when {
        hours == 0 -> stringResource(Res.string.wird_short_minutes, rest)
        minutes % MINUTES_IN_HOUR == 0 -> stringResource(Res.string.wird_short_hours, hours.toArabicIndicDigits())
        else -> stringResource(Res.string.wird_short_time, hours.toArabicIndicDigits(), rest)
    }
}

private const val MINUTES_IN_HOUR = 60
