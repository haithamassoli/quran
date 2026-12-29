package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.weekdayOf
import com.haithamassoli.aywabayan.ui.designsystem.ArabicCount
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.arabicCount
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.hifz.MinuteForms
import com.haithamassoli.aywabayan.ui.hifz.MinuteFormsAfter
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.WeekdayNames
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
import com.haithamassoli.aywabayan.ui.resources.wird_khatmas_few
import com.haithamassoli.aywabayan.ui.resources.wird_khatmas_many
import com.haithamassoli.aywabayan.ui.resources.wird_khatmas_one
import com.haithamassoli.aywabayan.ui.resources.wird_khatmas_two
import com.haithamassoli.aywabayan.ui.resources.wird_minute
import com.haithamassoli.aywabayan.ui.resources.wird_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_not_begun_of
import com.haithamassoli.aywabayan.ui.resources.wird_page
import com.haithamassoli.aywabayan.ui.resources.wird_pages
import com.haithamassoli.aywabayan.ui.resources.wird_pages_two_after
import com.haithamassoli.aywabayan.ui.resources.wird_progress_of
import com.haithamassoli.aywabayan.ui.resources.wird_quarters_few
import com.haithamassoli.aywabayan.ui.resources.wird_quarters_many
import com.haithamassoli.aywabayan.ui.resources.wird_quarters_one
import com.haithamassoli.aywabayan.ui.resources.wird_quarters_other
import com.haithamassoli.aywabayan.ui.resources.wird_quarters_two
import com.haithamassoli.aywabayan.ui.resources.wird_short_hours
import com.haithamassoli.aywabayan.ui.resources.wird_short_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_short_time
import com.haithamassoli.aywabayan.ui.resources.wird_today
import com.haithamassoli.aywabayan.ui.resources.wird_tomorrow
import com.haithamassoli.aywabayan.ui.resources.wird_weeks_few
import com.haithamassoli.aywabayan.ui.resources.wird_weeks_many
import com.haithamassoli.aywabayan.ui.resources.wird_weeks_one
import com.haithamassoli.aywabayan.ui.resources.wird_weeks_other
import com.haithamassoli.aywabayan.ui.resources.wird_weeks_two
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

/** [dayLabel], and «اليوم» for [today]. */
@Composable
internal fun comingDay(
    day: Int,
    today: Int,
): String = if (day == today) stringResource(Res.string.wird_today) else dayLabel(day, today)

/** «الأحد» for a day of the coming week, «غدًا» for the next one, and the date for one further off or past. */
@Composable
internal fun dayLabel(
    day: Int,
    today: Int,
): String =
    when (day - today) {
        1 -> stringResource(Res.string.wird_tomorrow)
        in 2..DAYS_NAMED -> stringResource(WeekdayNames[weekdayOf(day)])
        else -> dateText(day, today)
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

/** A week from today has the name of today, which would read as today itself. */
internal const val DAYS_NAMED = 6
