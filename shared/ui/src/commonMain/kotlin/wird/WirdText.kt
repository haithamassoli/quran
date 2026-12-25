package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.wird.weekdayOf
import com.haithamassoli.aywabayan.ui.bookmarks.formatDate
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.hifz.MinuteForms
import com.haithamassoli.aywabayan.ui.hifz.MinuteFormsAfter
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.WeekdayNames
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_pages_few
import com.haithamassoli.aywabayan.ui.resources.hifz_pages_many
import com.haithamassoli.aywabayan.ui.resources.hifz_pages_one
import com.haithamassoli.aywabayan.ui.resources.wird_pages_two_after
import com.haithamassoli.aywabayan.ui.resources.wird_tomorrow
import com.haithamassoli.aywabayan.ui.resources.wird_weeks_few
import com.haithamassoli.aywabayan.ui.resources.wird_weeks_many
import com.haithamassoli.aywabayan.ui.resources.wird_weeks_one
import com.haithamassoli.aywabayan.ui.resources.wird_weeks_other
import com.haithamassoli.aywabayan.ui.resources.wird_weeks_two
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

// How «وردي» says amounts and days.

internal val DayForms = com.haithamassoli.aywabayan.ui.hifz.DayForms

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

internal fun formsOf(pages: Boolean): CountForms = if (pages) PageForms else MinuteForms

/** After a preposition, where two is «دقيقتين» and «صفحتين». */
internal fun formsAfter(pages: Boolean): CountForms = if (pages) PageFormsAfter else MinuteFormsAfter

/** «الأحد» for a day of the coming week, «غدًا» for the next one, and the date for one further off or past. */
@Composable
internal fun dayLabel(
    day: Int,
    today: Int,
): String =
    when (day - today) {
        1 -> stringResource(Res.string.wird_tomorrow)
        in 2..DAYS_NAMED -> stringResource(WeekdayNames[weekdayOf(day)])
        else -> dateText(day)
    }

internal fun dateText(day: Int): String = formatDate(LocalDate.fromEpochDays(day))

/** A week from today has the name of today, which would read as today itself. */
internal const val DAYS_NAMED = 6
