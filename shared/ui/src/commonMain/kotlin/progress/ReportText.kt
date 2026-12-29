package com.haithamassoli.aywabayan.ui.progress

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.hifz.HifzGoalKind
import com.haithamassoli.aywabayan.core.hifz.HifzGoalView
import com.haithamassoli.aywabayan.core.hifz.HifzPlace
import com.haithamassoli.aywabayan.core.hifz.HifzTargetView
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.hifz.partsText
import com.haithamassoli.aywabayan.ui.hifz.surahName
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.progress_report_ayah
import com.haithamassoli.aywabayan.ui.resources.progress_report_ayahs
import com.haithamassoli.aywabayan.ui.resources.progress_report_goal_by
import com.haithamassoli.aywabayan.ui.resources.progress_report_goal_done
import com.haithamassoli.aywabayan.ui.resources.progress_report_goal_exam
import com.haithamassoli.aywabayan.ui.resources.progress_report_goal_left
import com.haithamassoli.aywabayan.ui.resources.progress_report_goal_taraweeh
import org.jetbrains.compose.resources.stringResource

// How the page of «التقرير» says a place, and what the reader is on the way to.

@Composable
internal fun HifzPlace.text(): String {
    val name = surahName(surah)
    return when {
        from == 1 && to == Surahs.all[surah - 1].ayahCount -> {
            name
        }

        from == to -> {
            stringResource(Res.string.progress_report_ayah, name, from.toArabicIndicDigits())
        }

        else -> {
            stringResource(Res.string.progress_report_ayahs, name, from.toArabicIndicDigits(), to.toArabicIndicDigits())
        }
    }
}

@Composable
internal fun HifzTargetView.text(
    today: Int,
    counts: Boolean,
): String =
    listOfNotNull(
        partsText(target.scope),
        when {
            pagesLeft == 0 -> stringResource(Res.string.progress_report_goal_done)
            counts -> stringResource(Res.string.progress_report_goal_left, counted(pagesLeft, PageForms))
            else -> null
        },
        target.by?.takeIf { pagesLeft > 0 }?.let {
            stringResource(
                Res.string.progress_report_goal_by,
                dateText(it, today),
            )
        },
    ).joinToString("، ")

@Composable
internal fun HifzGoalView.text(today: Int): String =
    stringResource(
        if (goal.kind == HifzGoalKind.EXAM) {
            Res.string.progress_report_goal_exam
        } else {
            Res.string.progress_report_goal_taraweeh
        },
        dateText(goal.day, today),
    )
