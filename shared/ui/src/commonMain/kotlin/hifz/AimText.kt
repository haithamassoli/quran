package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.hifz.HifzAhead
import com.haithamassoli.aywabayan.core.hifz.HifzGoalKind
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzScope
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.components.FirstDay
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_all
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_amma
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_juzs
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_late_few
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_late_many
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_late_one
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_late_other
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_late_two
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_memorize
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_review
import com.haithamassoli.aywabayan.ui.resources.hifz_aim_surahs
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_kind_exam
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_kind_taraweeh
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_none
import com.haithamassoli.aywabayan.ui.resources.hifz_goal_when
import com.haithamassoli.aywabayan.ui.resources.hifz_new_half
import com.haithamassoli.aywabayan.ui.resources.hifz_new_page
import com.haithamassoli.aywabayan.ui.resources.hifz_page
import com.haithamassoli.aywabayan.ui.resources.hifz_range_pages
import com.haithamassoli.aywabayan.ui.resources.hifz_today
import com.haithamassoli.aywabayan.ui.wird.dayLabel
import com.haithamassoli.aywabayan.ui.wird.surahTitle
import org.jetbrains.compose.resources.stringResource

// How «هدفي» says what is to be memorized, how much a day and by when.

/** After «بعد موعدك» and «قبل موعدك». */
internal val LateForms =
    CountForms(
        Res.string.hifz_aim_late_one,
        Res.string.hifz_aim_late_two,
        Res.string.hifz_aim_late_few,
        Res.string.hifz_aim_late_many,
        Res.string.hifz_aim_late_other,
    )

/** «حفظ جزء عمّ». */
@Composable
internal fun aimText(scope: HifzScope): String = stringResource(Res.string.hifz_aim_memorize, partsText(scope))

/** «جزء عمّ», «سورة الملك», and one stretch by its ends, as «هدفي» sets no other. */
@Composable
internal fun partsText(scope: HifzScope): String {
    val juzs = scope.juzs
    val surahs = scope.surahs
    val pages = scope.pages.singleOrNull()
    return when {
        scope.isEverything || juzs.size == MushafUnits.JUZS -> {
            stringResource(Res.string.hifz_aim_all)
        }

        juzs == listOf(MushafUnits.JUZS) -> {
            stringResource(Res.string.hifz_aim_amma)
        }

        juzs.isStretch() -> {
            stringResource(
                Res.string.hifz_aim_juzs,
                juzs.first().toArabicIndicDigits(),
                juzs.last().toArabicIndicDigits(),
            )
        }

        surahs.isStretch() -> {
            stringResource(Res.string.hifz_aim_surahs, surahName(surahs.first()), surahName(surahs.last()))
        }

        surahs.size == 1 -> {
            surahTitle(surahs.single())
        }

        pages != null && pages.first == pages.last -> {
            stringResource(Res.string.hifz_page, pages.first.toArabicIndicDigits())
        }

        pages != null -> {
            stringResource(
                Res.string.hifz_range_pages,
                pages.first.toArabicIndicDigits(),
                pages.last.toArabicIndicDigits(),
            )
        }

        else -> {
            scopeText(scope)
        }
    }
}

private fun List<Int>.isStretch(): Boolean = size > 1 && zipWithNext().all { (one, next) -> next == one + 1 }

/** «٣ أسطر», and the amounts that have a name by it. */
@Composable
internal fun amountText(lines: Int): String =
    when (lines) {
        HALF_PAGE -> stringResource(Res.string.hifz_new_half)
        WHOLE_PAGE -> stringResource(Res.string.hifz_new_page)
        else -> counted(lines, LineForms)
    }

/** What is set now, for the row that opens «هدفي». */
@Composable
internal fun aimSummary(
    plan: HifzPlan,
    today: Int,
): String {
    val target = plan.target
    val goal = plan.goal
    val by = target?.by ?: goal?.day
    val what =
        when {
            target != null -> aimText(target.scope)
            goal == null -> stringResource(Res.string.hifz_goal_none)
            goal.kind == HifzGoalKind.EXAM -> stringResource(Res.string.hifz_goal_kind_exam)
            else -> stringResource(Res.string.hifz_goal_kind_taraweeh)
        }
    return if (by == null) what else stringResource(Res.string.hifz_goal_when, what, dateText(by, today))
}

/** The days a plan begins with. Whoever hid the counts sees what each asks for and not how much. */
@Composable
internal fun firstDays(
    days: List<HifzAhead>,
    today: Int,
    quiet: Boolean,
): List<FirstDay> =
    days.map { ahead ->
        val lesson = ahead.new.isNotEmpty()
        FirstDay(
            day = if (ahead.day == today) stringResource(Res.string.hifz_today) else dayLabel(ahead.day, today),
            place = if (lesson) placesText(ahead.new) else stringResource(Res.string.hifz_aim_review),
            amount =
                when {
                    quiet -> ""
                    lesson -> counted(ahead.lines, LineForms)
                    else -> counted(ahead.review, PageForms)
                },
        )
    }

internal const val HALF_PAGE = 8
internal const val WHOLE_PAGE = 15
