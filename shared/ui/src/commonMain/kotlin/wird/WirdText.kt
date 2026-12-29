package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.weekdayOf
import com.haithamassoli.aywabayan.ui.designsystem.ArabicCount
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.arabicCount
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
import com.haithamassoli.aywabayan.ui.resources.wird_date
import com.haithamassoli.aywabayan.ui.resources.wird_date_year
import com.haithamassoli.aywabayan.ui.resources.wird_khatmas_few
import com.haithamassoli.aywabayan.ui.resources.wird_khatmas_many
import com.haithamassoli.aywabayan.ui.resources.wird_khatmas_one
import com.haithamassoli.aywabayan.ui.resources.wird_khatmas_two
import com.haithamassoli.aywabayan.ui.resources.wird_minute
import com.haithamassoli.aywabayan.ui.resources.wird_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_month_1
import com.haithamassoli.aywabayan.ui.resources.wird_month_10
import com.haithamassoli.aywabayan.ui.resources.wird_month_11
import com.haithamassoli.aywabayan.ui.resources.wird_month_12
import com.haithamassoli.aywabayan.ui.resources.wird_month_2
import com.haithamassoli.aywabayan.ui.resources.wird_month_3
import com.haithamassoli.aywabayan.ui.resources.wird_month_4
import com.haithamassoli.aywabayan.ui.resources.wird_month_5
import com.haithamassoli.aywabayan.ui.resources.wird_month_6
import com.haithamassoli.aywabayan.ui.resources.wird_month_7
import com.haithamassoli.aywabayan.ui.resources.wird_month_8
import com.haithamassoli.aywabayan.ui.resources.wird_month_9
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
import kotlinx.datetime.LocalDate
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

/** «١٢ يناير», and «١٢ يناير ٢٠٢٨» in another year than [today]'s. */
@Composable
internal fun dateText(
    day: Int,
    today: Int,
): String = DateWords(day, today).run { stringResource(form, date, stringResource(month), year) }

/** A date before its month is read, as the widgets and the notifications read it outside the composition. */
internal class DateWords(
    day: Int,
    today: Int,
) {
    private val on = LocalDate.fromEpochDays(day)
    private val now = LocalDate.fromEpochDays(today)
    val form = if (on.year == now.year) Res.string.wird_date else Res.string.wird_date_year
    val date = on.day.toArabicIndicDigits()
    val month = MonthNames[on.month.ordinal]
    val year = on.year.toArabicIndicDigits()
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

internal val MonthNames =
    listOf(
        Res.string.wird_month_1,
        Res.string.wird_month_2,
        Res.string.wird_month_3,
        Res.string.wird_month_4,
        Res.string.wird_month_5,
        Res.string.wird_month_6,
        Res.string.wird_month_7,
        Res.string.wird_month_8,
        Res.string.wird_month_9,
        Res.string.wird_month_10,
        Res.string.wird_month_11,
        Res.string.wird_month_12,
    )

private const val MINUTES_IN_HOUR = 60

/** A week from today has the name of today, which would read as today itself. */
internal const val DAYS_NAMED = 6
