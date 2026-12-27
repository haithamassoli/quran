package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzAnswer
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.core.hifz.PLACEMENT_ROUND
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.search.SimilarTable
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_complete
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_continue
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_examiner
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_first
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_join
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_order
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_place
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_previous
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_similar_after
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_similar_go_on
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_surahs
import com.haithamassoli.aywabayan.ui.resources.hifz_question
import org.jetbrains.compose.resources.stringResource

/**
 * One question. Most are recited from memory: to the microphone, which marks what it heard, or alone with the answer
 * graded by the reader once it shows. An order, a surah or one of two ayahs is chosen, and the app knows whether it is
 * right.
 *
 * @param similar the scholars' table, which sets two ayahs beside each other by the words they are known for.
 */
@Composable
internal fun QuestionPage(
    spec: HifzTestSpec,
    run: HifzTestRun,
    question: HifzQuestion,
    rows: List<SearchableAyah>,
    similar: SimilarTable?,
    voice: TestVoice,
    back: () -> Unit,
    answer: (HifzAnswer) -> Unit,
) {
    val examined = spec.examiner == HifzExaminer.PERSON
    // The one who listens holds the phone, and follows the answer from the start.
    val state = rememberQuestionState(revealed = examined)
    val posed = remember(question, rows, similar) { PosedQuestion(question, rows, similar) }
    val take =
        remember(posed, voice) {
            AnswerTake(voice, question, posed.words, spec.request.lines, spec.marking != null) { state.heard = it }
        }.takeIf { posed.recited && !examined }
    if (take != null) AnswerTakeHost(take, voice)
    HifzScaffold(
        testTitle(spec),
        back,
        header = { Segments(run, spec.kind) },
        foot = { QuestionFoot(posed, spec.marking != null, state, take, answer) },
    ) {
        Hint(
            stringResource(
                Res.string.hifz_question,
                (run.answers.size + 1).toArabicIndicDigits(),
                asked(run, spec.kind).toArabicIndicDigits(),
            ),
        )
        Text(
            when {
                posed.cue != null -> instruction(posed.cue)
                examined -> stringResource(Res.string.hifz_ask_examiner, counted(spec.request.lines, LineForms))
                else -> instruction(posed, spec)
            },
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMediumEmphasized,
        )
        if (posed.chosen) Choices(posed, state) else Recalled(posed, state, take)
    }
}

/** A question with what it is asked by, worked out once: finding the places that read the same goes over the Quran. */
internal class PosedQuestion(
    val question: HifzQuestion,
    val rows: List<SearchableAyah>,
    val similar: SimilarTable?,
) {
    val row = rows[question.ayah]
    val cue = similar?.let { question.cue(rows, it) }

    /** The other places where the ayah asked about reads the same. */
    val repeats = question.repeats(rows)
    val before = question.before(rows, similar)
    val words = question.answerWords(rows)

    /** The answer is one of a few on the screen, and not said from memory. */
    val chosen = question.choosing && cue == null && repeats.isEmpty()

    /** It can be recited to the microphone: a take is of one surah, and of whole ayahs. */
    val recited =
        !question.choosing && cue == null && repeats.isEmpty() &&
            rows[question.first].key.surah == rows[question.last].key.surah
}

@Composable
private fun ColumnScope.Choices(
    posed: PosedQuestion,
    state: QuestionState,
) {
    val choose = { right: Boolean -> state.chosen = right }
    when (posed.question.kind) {
        HifzQuestionKind.ORDER -> OrderAnswer(posed.question, posed.rows, state.chosen, choose)
        HifzQuestionKind.PLACE -> PlaceAnswer(posed.question, posed.row, state.chosen, choose)
        else -> SimilarAnswer(posed.question, posed.rows, posed.similar, posed.before, state.chosen, choose)
    }
}

@Composable
private fun ColumnScope.Recalled(
    posed: PosedQuestion,
    state: QuestionState,
    take: AnswerTake?,
) {
    when {
        posed.cue != null -> {
            CueAnswer(posed.cue, posed.question, posed.rows, posed.similar, state.revealed)
        }

        posed.repeats.isNotEmpty() -> {
            RepeatedAnswer(posed.row, posed.repeats, state.revealed)
        }

        else -> {
            RecalledAnswer(posed.question, posed.rows, state.answered, posed.words, state.heard)
            when {
                take == null || state.answered -> Unit
                take.running -> ListeningAnswer(take, posed.words)
                take.unheard -> UnheardAnswer()
            }
        }
    }
}

private val HifzQuestion.choosing: Boolean
    get() =
        when (kind) {
            HifzQuestionKind.ORDER, HifzQuestionKind.PLACE, HifzQuestionKind.SIMILAR -> true
            else -> false
        }

/** A placement stops as soon as it knows, so it shows its round and not all the questions it may ask. */
private fun asked(
    run: HifzTestRun,
    kind: HifzTestKind,
): Int =
    if (kind == HifzTestKind.PLACEMENT && run.answers.size < PLACEMENT_ROUND) {
        minOf(PLACEMENT_ROUND, run.questions.size)
    } else {
        run.questions.size
    }

@Composable
private fun Segments(
    run: HifzTestRun,
    kind: HifzTestKind,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(bottom = 12.dp).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(asked(run, kind)) { index ->
            Box(
                Modifier.weight(1f).height(8.dp).background(
                    if (index <= run.answers.size) scheme.primary else scheme.surfaceVariant,
                    CircleShape,
                ),
            )
        }
    }
}

@Composable
private fun instruction(cue: CueRows): String {
    val asks = if (cue.before == null) Res.string.hifz_ask_similar_go_on else Res.string.hifz_ask_similar_after
    return stringResource(asks, surahName(cue.surah))
}

@Composable
private fun instruction(
    posed: PosedQuestion,
    spec: HifzTestSpec,
): String {
    val question = posed.question
    val row = posed.row
    return when (question.kind) {
        HifzQuestionKind.CONTINUE -> {
            stringResource(Res.string.hifz_ask_continue, counted(spec.request.lines, LineForms))
        }

        HifzQuestionKind.COMPLETE -> {
            stringResource(Res.string.hifz_ask_complete)
        }

        HifzQuestionKind.PREVIOUS -> {
            stringResource(Res.string.hifz_ask_previous)
        }

        HifzQuestionKind.FIRST -> {
            stringResource(Res.string.hifz_ask_first, row.page.toArabicIndicDigits())
        }

        HifzQuestionKind.JOIN -> {
            stringResource(Res.string.hifz_ask_join)
        }

        HifzQuestionKind.SURAHS -> {
            stringResource(Res.string.hifz_ask_surahs)
        }

        HifzQuestionKind.ORDER -> {
            stringResource(Res.string.hifz_ask_order)
        }

        HifzQuestionKind.PLACE -> {
            stringResource(Res.string.hifz_ask_place)
        }

        HifzQuestionKind.SIMILAR -> {
            similarInstruction(
                posed.rows[question.first].key,
                row.key,
                posed.repeats.size,
                after = posed.before != null,
            )
        }
    }
}
