package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.core.wird.weekdayOf
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.hifz.WeekdayNames
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.marks_yesterday
import com.haithamassoli.aywabayan.ui.resources.wird_today
import com.haithamassoli.aywabayan.ui.resources.wird_tomorrow
import org.jetbrains.compose.resources.stringResource

/** How the wird went on its [day]. Nothing of a day to come: it has not been asked for yet. */
@Composable
internal fun WirdStand.saidOn(
    day: Int,
    today: Int,
): String? {
    val how =
        when {
            state == WirdState.DUE && day > today -> null

            // The day a wird began is not judged, and it is over all the same.
            state == WirdState.DUE && day < today -> if (value > 0) WirdState.PART else WirdState.MISSED

            state == WirdState.DUE && value > 0 -> WirdState.PART

            else -> state
        }
    return how?.said?.let { stringResource(it) }
}

/** «الأربعاء», and «غدًا», «أمس» or «اليوم» for the days that have a name of their own. */
@Composable
internal fun dayName(
    day: Int,
    today: Int,
): String =
    when (day - today) {
        -1 -> stringResource(Res.string.marks_yesterday)
        0 -> stringResource(Res.string.wird_today)
        1 -> stringResource(Res.string.wird_tomorrow)
        else -> stringResource(WeekdayNames[weekdayOf(day)])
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

/** A week from today has the name of today, which would read as today itself. */
internal const val DAYS_NAMED = 6
