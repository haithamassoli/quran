package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.hifz.HifzExaminer
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.Quiet
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundGroup
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsChoicesRow
import com.haithamassoli.aywabayan.ui.designsystem.decimalLabel
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_examiner
import com.haithamassoli.aywabayan.ui.resources.hifz_examiner_app
import com.haithamassoli.aywabayan.ui.resources.hifz_examiner_app_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_examiner_person
import com.haithamassoli.aywabayan.ui.resources.hifz_examiner_person_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_marks
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_opening
import com.haithamassoli.aywabayan.ui.resources.hifz_setup_prompt
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The app stops the reader as an examiner does, or someone holds the phone and counts. */
@Composable
internal fun ExaminerChoice(
    examiner: HifzExaminer,
    choose: (HifzExaminer) -> Unit,
) {
    Part(Res.string.hifz_examiner) {
        ConnectedChoices(
            listOf(stringResource(Res.string.hifz_examiner_app), stringResource(Res.string.hifz_examiner_person)),
            examiner.ordinal,
            { choose(HifzExaminer.entries[it]) },
        )
        Quiet(
            stringResource(
                when (examiner) {
                    HifzExaminer.APP -> Res.string.hifz_examiner_app_hint
                    HifzExaminer.PERSON -> Res.string.hifz_examiner_person_hint
                },
            ),
        )
    }
}

/** What an exam takes off. */
@Composable
internal fun MarkRows(
    draft: TestDraft,
    change: (TestDraft) -> Unit,
) {
    val marking = draft.marking
    Part(Res.string.hifz_setup_marks) {
        RoundGroup {
            MarkRow(Res.string.hifz_setup_prompt, PromptMarks, marking.prompt) {
                change(draft.copy(marking = marking.copy(prompt = it)))
            }
            MarkRow(Res.string.hifz_setup_opening, OpeningMarks, marking.opening) {
                change(draft.copy(marking = marking.copy(opening = it)))
            }
        }
    }
}

/** Marks are kept in hundredths, so that a quarter of one stays exact. */
@Composable
private fun MarkRow(
    title: StringResource,
    values: List<Int>,
    value: Int,
    change: (Int) -> Unit,
) {
    SettingsChoicesRow(
        stringResource(title),
        values.map { decimalLabel(it / HUNDREDTHS) },
        values.indexOf(value),
        { change(values[it]) },
        ListItemDefaults.shapes(),
    )
}

private const val HUNDREDTHS = 100.0
private val PromptMarks = listOf(25, 50, 100)
private val OpeningMarks = listOf(50, 100, 200)
