package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzAnswer
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.hintedGrade
import com.haithamassoli.aywabayan.ui.designsystem.components.Notice
import com.haithamassoli.aywabayan.ui.designsystem.components.PrimaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.QuietButton
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_again
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_say
import com.haithamassoli.aywabayan.ui.resources.hifz_how_answer
import com.haithamassoli.aywabayan.ui.resources.hifz_next
import com.haithamassoli.aywabayan.ui.resources.hifz_pair_mixed
import com.haithamassoli.aywabayan.ui.resources.hifz_pair_right
import com.haithamassoli.aywabayan.ui.resources.hifz_postpone
import com.haithamassoli.aywabayan.ui.resources.hifz_postpone_undo
import com.haithamassoli.aywabayan.ui.resources.hifz_postponed
import com.haithamassoli.aywabayan.ui.resources.hifz_reveal
import com.haithamassoli.aywabayan.ui.resources.ic_history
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
    follow: AnswerFollow,
    postpone: (() -> Unit)?,
    answer: (HifzAnswer) -> Unit,
) {
    val question = posed.question
    val pair = posed.cue != null && !exam
    val done = state.done
    when {
        pair && done.revealed -> PairGrades { answer(HifzAnswer(question, it)) }
        posed.chosen -> Chosen(question, done.chosen, postpone, answer)
        take?.running == true -> ListeningFoot(take, posed.words, follow)
        !done.answered -> Asking(take, done.hints, postpone) { state.change { copy(revealed = true) } }
        exam -> ExamMarks(question, state, answer)
        else -> Grading(question, state, answer)
    }
}

/** Whether the choice was right, and the way on. Before there is one, only the way past the question. */
@Composable
private fun ColumnScope.Chosen(
    question: HifzQuestion,
    right: Boolean?,
    postpone: (() -> Unit)?,
    answer: (HifzAnswer) -> Unit,
) {
    if (right == null) {
        if (postpone != null) PostponeButton(postpone)
        return
    }
    Verdict(right)
    PrimaryButton(stringResource(Res.string.hifz_next), {
        answer(HifzAnswer(question, if (right) HifzStrength.STRONG else HifzStrength.WEAK))
    })
}

/** Reciting to the microphone first, then looking at the answer. Without a [take] there is only the second. */
@Composable
private fun ColumnScope.Asking(
    take: AnswerTake?,
    hints: Int,
    postpone: (() -> Unit)?,
    reveal: () -> Unit,
) {
    if (take == null) {
        PrimaryButton(stringResource(Res.string.hifz_reveal), reveal, icon = Res.drawable.ic_visibility)
        if (postpone != null) PostponeButton(postpone)
    } else {
        PrimaryButton(
            stringResource(if (take.unheard) Res.string.hifz_answer_again else Res.string.hifz_answer_say),
            { take.request(hints) },
            icon = Res.drawable.ic_recite,
            large = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val part = Modifier.weight(1f)
            QuietButton(stringResource(Res.string.hifz_reveal), reveal, part, Res.drawable.ic_visibility)
            if (postpone != null) PostponeButton(postpone, part)
        }
    }
}

@Composable
private fun PostponeButton(
    postpone: () -> Unit,
    modifier: Modifier = Modifier,
) = QuietButton(stringResource(Res.string.hifz_postpone), postpone, modifier, Res.drawable.ic_history)

/** The question before this one was put off. Over the buttons, until the reader does something with the one now. */
@Composable
internal fun ColumnScope.Postponed(undo: () -> Unit) {
    Notice(
        stringResource(Res.string.hifz_postponed),
        Modifier
            .align(Alignment.CenterHorizontally)
            .fadesIn()
            .semantics { liveRegion = LiveRegionMode.Polite },
        action = stringResource(Res.string.hifz_postpone_undo),
        onAction = undo,
    )
}

/** The reader's own word for how it went, unless they go on with what the microphone made of it. */
@Composable
private fun ColumnScope.Grading(
    question: HifzQuestion,
    state: QuestionState,
    answer: (HifzAnswer) -> Unit,
) {
    val done = state.done
    val proposed = done.heard?.grade?.let { hintedGrade(it, done.hints) }
    val ayahs = done.heard?.ayahs.orEmpty()
    val finish = { grade: HifzStrength -> answer(HifzAnswer(question, grade, ayahs = ayahs)) }
    if (proposed != null && !done.changing) {
        HeardGrade(proposed) { state.change { copy(changing = true) } }
        PrimaryButton(stringResource(Res.string.hifz_next), { finish(proposed) }, large = true)
    } else {
        Text(stringResource(Res.string.hifz_how_answer), style = MaterialTheme.typography.titleSmall)
        StrengthChoices(done.grades, { it.gradeLabel }, finish)
    }
}

/** Only whether the two were told apart: a word forgotten further on is a matter of the page, not of the pair. */
@Composable
private fun PairGrades(answer: (HifzStrength) -> Unit) =
    StrengthChoices(
        listOf(HifzStrength.STRONG, HifzStrength.FAIR),
        { if (it == HifzStrength.STRONG) Res.string.hifz_pair_right else Res.string.hifz_pair_mixed },
    ) { answer(if (it == HifzStrength.STRONG) it else HifzStrength.WEAK) }
