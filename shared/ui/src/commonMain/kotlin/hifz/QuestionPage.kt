package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzExaminer
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.core.hifz.PLACEMENT_ROUND
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.search.SimilarTable
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.Hint
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.components.withoutQuranMarks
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
import com.haithamassoli.aywabayan.ui.resources.hifz_end
import com.haithamassoli.aywabayan.ui.resources.hifz_postponed_tag
import com.haithamassoli.aywabayan.ui.resources.hifz_question
import com.haithamassoli.aywabayan.ui.resources.hifz_question_number
import com.haithamassoli.aywabayan.ui.resources.hifz_question_of
import com.haithamassoli.aywabayan.ui.resources.hifz_time_left
import com.haithamassoli.aywabayan.ui.resources.hifz_time_up
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

/**
 * One question. Most are recited from memory: to the microphone, which marks what it heard, or alone with the answer
 * graded by the reader once it shows. An order, a surah or one of two ayahs is chosen, and the app knows whether it is
 * right.
 */
@Composable
internal fun QuestionPage(
    spec: HifzTestSpec,
    test: TestProgress,
    question: HifzQuestion,
    rows: List<SearchableAyah>,
    voice: TestVoice,
    back: () -> Unit,
) {
    val examined = spec.examiner == HifzExaminer.PERSON
    // The one this page shows: a second press comes when the next is already asked.
    val run = remember { test.run } ?: return
    // The one who listens holds the phone, and follows the answer from the start.
    val state = rememberQuestionState(revealed = examined)
    val posed = remember(question, rows, test.similar) { PosedQuestion(question, rows, test.similar) }
    val take =
        remember(posed, voice) {
            AnswerTake(voice, question, posed.words, spec.request.lines, spec.marking != null) { heard ->
                state.change { copy(heard = heard) }
            }
        }.takeIf { posed.recited && !examined }
    if (take != null) AnswerTakeHost(take, voice)
    val scroll = rememberScrollState()
    val follow = remember(scroll) { AnswerFollow(scroll) }
    val untouched = state.done.untouched && take?.running != true
    val postpone = { test.postpone(run) }.takeIf { untouched && test.postponable }
    val undo = { test.undoPostpone(run) }.takeIf { untouched && run.justPostponed && take?.unheard != true }
    val wide = LocalWindowShape.current.wide
    val ask = @Composable { Asked(posed, spec, over = test.left == Duration.ZERO, run.returned) }
    HifzPanes(
        testTitle(spec),
        back,
        actions = { Standing(spec, test) },
        header = test.run?.takeUnless { spec.open }?.let { run -> { Segments(run, spec.kind) } },
        foot = {
            if (undo != null) Postponed(undo)
            QuestionFoot(posed, spec.marking != null, state, take, follow, postpone) {
                test.answer(run.answers.size, it)
            }
        },
        first = {
            if (!wide) ask()
            PostponeSwipe(postpone) {
                if (posed.chosen) Choices(posed, state) else Recalled(posed, spec, state, take, follow)
            }
        },
        second = { if (wide) ask() },
        scroll = scroll,
    )
}

/** What the question asks, and what is to be known of it: that the time is [over], or that it was put off before. */
@Composable
private fun Asked(
    posed: PosedQuestion,
    spec: HifzTestSpec,
    over: Boolean,
    returned: Boolean,
) {
    if (over) TimeUp()
    if (returned) Hint(stringResource(Res.string.hifz_postponed_tag))
    Text(
        when {
            posed.cue != null -> {
                instruction(posed.cue)
            }

            spec.examiner == HifzExaminer.PERSON -> {
                stringResource(Res.string.hifz_ask_examiner, counted(spec.request.lines, LineForms))
            }

            else -> {
                instruction(posed, spec)
            }
        },
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineMediumEmphasized,
    )
}

/** How far the test has come: the time left, the number of the question, and of how many it is one. */
@Composable
private fun RowScope.Standing(
    spec: HifzTestSpec,
    test: TestProgress,
) {
    val run = test.run ?: return
    val number = (run.answers.size + 1).toArabicIndicDigits()
    val left = test.left
    val all = asked(run, spec.kind).toArabicIndicDigits()
    val said =
        when {
            left != null -> stringResource(Res.string.hifz_time_left, clockText(left))
            spec.open -> stringResource(Res.string.hifz_question_number, number)
            else -> stringResource(Res.string.hifz_question, number, all)
        }
    Text(
        when {
            left != null -> clockText(left)
            spec.open -> said
            else -> stringResource(Res.string.hifz_question_of, number, all)
        },
        Modifier.padding(horizontal = 12.dp).semantics { contentDescription = said },
        style = MaterialTheme.typography.titleMediumEmphasized,
    )
    if (spec.open && run.answers.isNotEmpty()) {
        TextButton(onClick = test::end, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.hifz_end)) }
    }
}

/** «٤:٠٥». */
private fun clockText(left: Duration): String {
    val seconds = left.inWholeSeconds % SECONDS
    return "${left.inWholeMinutes.toInt().toArabicIndicDigits()}:" +
        "$seconds".padStart(2, '0').withArabicIndicDigits()
}

/** The clock never takes a question away from who is answering it. */
@Composable
private fun TimeUp() {
    val look = HifzStrength.FAIR.look()
    RoundCard(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = look.fill) {
        Text(stringResource(Res.string.hifz_time_up), style = MaterialTheme.typography.titleSmall)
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
    val placeable = question.placeable

    /** Other ayahs begin with the words on the screen. */
    val common = placeable && question.alsoBegins(rows, words)

    /** The answer is one of a few on the screen, and not said from memory. */
    val chosen = question.choosing && cue == null && repeats.isEmpty()

    /** It can be recited to the microphone: a take is of one surah, and of whole ayahs. */
    val recited =
        !question.choosing && cue == null && repeats.isEmpty() &&
            rows[question.first].key.surah == rows[question.last].key.surah
}

private val SearchableAyah.shownText: String get() = text.withoutQuranMarks()

@Composable
private fun ColumnScope.Choices(
    posed: PosedQuestion,
    state: QuestionState,
) {
    val choose = { right: Boolean -> state.change { copy(chosen = right) } }
    val done = state.done
    when (posed.question.kind) {
        HifzQuestionKind.ORDER -> {
            val pick = { order: List<Int> -> state.change { copy(picked = order) } }
            OrderAnswer(posed.question, posed.rows, done.chosen, done.picked, pick, choose)
        }

        HifzQuestionKind.PLACE -> {
            PlaceAnswer(posed.question, posed.row, done.chosen, choose)
        }

        else -> {
            SimilarAnswer(posed.question, posed.rows, posed.similar, posed.before, done.chosen, choose)
        }
    }
}

@Composable
private fun ColumnScope.Recalled(
    posed: PosedQuestion,
    spec: HifzTestSpec,
    state: QuestionState,
    take: AnswerTake?,
    follow: AnswerFollow,
) {
    val done = state.done
    when {
        posed.cue != null -> {
            CueAnswer(posed.cue, posed.question, posed.rows, posed.similar, done.revealed)
        }

        posed.repeats.isNotEmpty() -> {
            RepeatedAnswer(posed.row, posed.repeats, done.revealed)
        }

        else -> {
            AnswerCard(posed, state, take, follow, spec.request.lines, exam = spec.marking != null)
            done.heard?.let { HeardLegend(it, posed.words) }
            if (take?.unheard == true && !done.answered) UnheardAnswer()
        }
    }
}

internal val HifzQuestion.choosing: Boolean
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
        Modifier.fillMaxWidth().clearAndSetSemantics {},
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

private const val SECONDS = 60
