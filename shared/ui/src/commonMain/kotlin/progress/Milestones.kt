package com.haithamassoli.aywabayan.ui.progress

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import com.haithamassoli.aywabayan.core.progress.Milestone
import com.haithamassoli.aywabayan.core.progress.MilestoneKind
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.IconTile
import com.haithamassoli.aywabayan.ui.designsystem.components.JoinedRows
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SectionTitle
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_history_all
import com.haithamassoli.aywabayan.ui.resources.hifz_history_line
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.progress_juz_done
import com.haithamassoli.aywabayan.ui.resources.progress_khatma_1
import com.haithamassoli.aywabayan.ui.resources.progress_khatma_10
import com.haithamassoli.aywabayan.ui.resources.progress_khatma_2
import com.haithamassoli.aywabayan.ui.resources.progress_khatma_3
import com.haithamassoli.aywabayan.ui.resources.progress_khatma_4
import com.haithamassoli.aywabayan.ui.resources.progress_khatma_5
import com.haithamassoli.aywabayan.ui.resources.progress_khatma_6
import com.haithamassoli.aywabayan.ui.resources.progress_khatma_7
import com.haithamassoli.aywabayan.ui.resources.progress_khatma_8
import com.haithamassoli.aywabayan.ui.resources.progress_khatma_9
import com.haithamassoli.aywabayan.ui.resources.progress_khatma_done
import com.haithamassoli.aywabayan.ui.resources.progress_khatma_number
import com.haithamassoli.aywabayan.ui.resources.progress_milestones
import com.haithamassoli.aywabayan.ui.resources.progress_quran_done
import org.jetbrains.compose.resources.stringResource

/** What the reader finished, the latest first. Nothing when there is none: this is no list of what is missing. */
@Composable
internal fun Milestones(
    milestones: List<Milestone>,
    today: Int,
    all: Boolean,
    showAll: () -> Unit,
) {
    if (milestones.isEmpty()) return
    SectionTitle(Res.string.progress_milestones)
    JoinedRows(if (all) milestones else milestones.take(FIRST_MILESTONES)) { milestone, shape ->
        RoundRow(
            milestone.title(),
            milestone.line(today),
            onClick = null,
            modifier = Modifier.semantics(mergeDescendants = true) {},
            shape = shape,
            leading = {
                IconTile(
                    if (milestone.kind == MilestoneKind.KHATMA) Res.drawable.ic_menu_book else Res.drawable.ic_check,
                )
            },
        )
    }
    if (!all && milestones.size > FIRST_MILESTONES) {
        TextButton(onClick = showAll) { Text(stringResource(Res.string.hifz_history_all)) }
    }
}

@Composable
private fun Milestone.title(): String =
    when (kind) {
        MilestoneKind.KHATMA -> stringResource(Res.string.progress_khatma_done)
        MilestoneKind.JUZ -> stringResource(Res.string.progress_juz_done, number.toArabicIndicDigits())
        MilestoneKind.QURAN -> stringResource(Res.string.progress_quran_done)
    }

/** «الختمة الثانية · ٣ نوفمبر», or the day alone. */
@Composable
private fun Milestone.line(today: Int): String {
    val date = dateText(day, today)
    if (kind != MilestoneKind.KHATMA) return date
    val which =
        Khatmas.getOrNull(number - 1)?.let { stringResource(it) }
            ?: stringResource(Res.string.progress_khatma_number, number.toArabicIndicDigits())
    return stringResource(Res.string.hifz_history_line, which, date)
}

private val Khatmas =
    listOf(
        Res.string.progress_khatma_1,
        Res.string.progress_khatma_2,
        Res.string.progress_khatma_3,
        Res.string.progress_khatma_4,
        Res.string.progress_khatma_5,
        Res.string.progress_khatma_6,
        Res.string.progress_khatma_7,
        Res.string.progress_khatma_8,
        Res.string.progress_khatma_9,
        Res.string.progress_khatma_10,
    )

private const val FIRST_MILESTONES = 5
