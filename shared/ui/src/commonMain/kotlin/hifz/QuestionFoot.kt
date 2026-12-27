package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.hifz.HifzAnswer
import com.haithamassoli.aywabayan.core.hifz.HifzHeard
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_again
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_say
import com.haithamassoli.aywabayan.ui.resources.hifz_how_answer
import com.haithamassoli.aywabayan.ui.resources.hifz_next
import com.haithamassoli.aywabayan.ui.resources.hifz_pair_mixed
import com.haithamassoli.aywabayan.ui.resources.hifz_pair_right
import com.haithamassoli.aywabayan.ui.resources.hifz_reveal
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_visibility
import org.jetbrains.compose.resources.stringResource

/** What the reader can do now: recite or look, say how it went, and go on. */
@Composable
internal fun ColumnScope.QuestionFoot(
    posed: PosedQuestion,
    exam: Boolean,
    state: QuestionState,
    take: AnswerTake?,
    answer: (HifzAnswer) -> Unit,
) {
    val question = posed.question
    val pair = posed.cue != null && !exam
    when {
        pair && state.revealed -> PairGrades { answer(HifzAnswer(question, it)) }
        posed.chosen -> Chosen(question, state.chosen, answer)
        take?.running == true -> ListeningFoot(take)
        !state.answered -> Asking(take) { state.revealed = true }
        exam -> ExamMarks(question, state.heard, answer)
        else -> Grading(question, state.heard, answer)
    }
}

/** Whether the choice was right, and the way on. Nothing before there is one. */
@Composable
private fun ColumnScope.Chosen(
    question: HifzQuestion,
    right: Boolean?,
    answer: (HifzAnswer) -> Unit,
) {
    if (right == null) return
    Verdict(right)
    PrimaryButton(stringResource(Res.string.hifz_next), {
        answer(HifzAnswer(question, if (right) HifzStrength.STRONG else HifzStrength.WEAK))
    })
}

/** Reciting to the microphone first, then looking at the answer. Without a [take] there is only the second. */
@Composable
private fun ColumnScope.Asking(
    take: AnswerTake?,
    reveal: () -> Unit,
) {
    if (take == null) {
        PrimaryButton(stringResource(Res.string.hifz_reveal), reveal, icon = Res.drawable.ic_visibility)
    } else {
        PrimaryButton(
            stringResource(if (take.unheard) Res.string.hifz_answer_again else Res.string.hifz_answer_say),
            take::request,
            icon = Res.drawable.ic_recite,
            large = true,
        )
        QuietButton(stringResource(Res.string.hifz_reveal), reveal, Res.drawable.ic_visibility)
    }
}

/** The reader's own word for how it went, unless they go on with what the microphone made of it, [heard]. */
@Composable
private fun ColumnScope.Grading(
    question: HifzQuestion,
    heard: HifzHeard?,
    answer: (HifzAnswer) -> Unit,
) {
    var changing by rememberSaveable { mutableStateOf(false) }
    val proposed = heard?.grade
    val finish = { grade: HifzStrength -> answer(HifzAnswer(question, grade, ayahs = heard?.ayahs.orEmpty())) }
    if (proposed != null && !changing) {
        HeardGrade(proposed) { changing = true }
        PrimaryButton(stringResource(Res.string.hifz_next), { finish(proposed) }, large = true)
    } else {
        Text(stringResource(Res.string.hifz_how_answer), style = MaterialTheme.typography.titleSmall)
        StrengthChoices(Grades, { it.gradeLabel }, finish)
    }
}

/** Only whether the two were told apart: a word forgotten further on is a matter of the page, not of the pair. */
@Composable
private fun PairGrades(answer: (HifzStrength) -> Unit) =
    StrengthChoices(
        listOf(HifzStrength.STRONG, HifzStrength.FAIR),
        { if (it == HifzStrength.STRONG) Res.string.hifz_pair_right else Res.string.hifz_pair_mixed },
    ) { answer(if (it == HifzStrength.STRONG) it else HifzStrength.WEAK) }
