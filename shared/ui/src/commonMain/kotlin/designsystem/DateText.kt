package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_date
import com.haithamassoli.aywabayan.ui.resources.wird_date_year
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
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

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
