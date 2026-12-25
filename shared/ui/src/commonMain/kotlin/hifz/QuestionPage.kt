package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzAnswer
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.core.hifz.PLACEMENT_ROUND
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.search.SimilarTable
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.DockIcon
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_complete
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_continue
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_first
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_join
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_order
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_place
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_previous
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_similar
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_similar_after
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_similar_first
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_similar_go_on
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_similar_same
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_similar_same_all
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_surahs
import com.haithamassoli.aywabayan.ui.resources.hifz_gave_up
import com.haithamassoli.aywabayan.ui.resources.hifz_how_answer
import com.haithamassoli.aywabayan.ui.resources.hifz_less
import com.haithamassoli.aywabayan.ui.resources.hifz_more
import com.haithamassoli.aywabayan.ui.resources.hifz_next
import com.haithamassoli.aywabayan.ui.resources.hifz_openings
import com.haithamassoli.aywabayan.ui.resources.hifz_pair_mixed
import com.haithamassoli.aywabayan.ui.resources.hifz_pair_right
import com.haithamassoli.aywabayan.ui.resources.hifz_prompts
import com.haithamassoli.aywabayan.ui.resources.hifz_question
import com.haithamassoli.aywabayan.ui.resources.hifz_reveal
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.ic_visibility
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * One question. Most are recited from memory and graded by the reader after the answer shows; an order, a surah or
 * one of two ayahs is chosen, and the app knows whether it is right.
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
    back: () -> Unit,
    answer: (HifzAnswer) -> Unit,
) {
    var revealed by rememberSaveable { mutableStateOf(false) }
    var chosen by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val row = rows[question.ayah]
    val cue = remember(question, rows, similar) { similar?.let { question.cue(rows, it) } }
    val repeats = remember(question, rows) { question.repeats(rows) }
    val choosing = cue == null && repeats.isEmpty() && question.choosing
    HifzScaffold(
        testTitle(spec),
        back,
        header = { Segments(run, spec.kind) },
        foot = {
            val pair = cue != null && spec.marking == null
            if (pair && revealed) {
                PairGrades { answer(HifzAnswer(question, it)) }
            } else {
                Answering(spec, question, chosen, waiting = choosing, revealed, { revealed = true }, answer)
            }
        },
    ) {
        Text(
            stringResource(
                Res.string.hifz_question,
                (run.answers.size + 1).toArabicIndicDigits(),
                asked(run, spec.kind).toArabicIndicDigits(),
            ),
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            if (cue != null) instruction(cue) else instruction(question, spec, rows, repeats.size),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmallEmphasized,
        )
        when {
            question.kind == HifzQuestionKind.ORDER -> OrderAnswer(question, rows, chosen) { chosen = it }
            question.kind == HifzQuestionKind.PLACE -> PlaceAnswer(question, row, chosen) { chosen = it }
            choosing -> SimilarAnswer(question, rows, similar, chosen) { chosen = it }
            cue != null -> CueAnswer(cue, question, rows, similar, revealed)
            repeats.isNotEmpty() -> RepeatedAnswer(row, repeats, revealed)
            else -> RecalledAnswer(question, rows, revealed)
        }
    }
}

/** What the reader does next: choose above, see the answer, say how it went, or go on. */
@Composable
private fun ColumnScope.Answering(
    spec: HifzTestSpec,
    question: HifzQuestion,
    right: Boolean?,
    waiting: Boolean,
    revealed: Boolean,
    reveal: () -> Unit,
    answer: (HifzAnswer) -> Unit,
) {
    when {
        right != null -> {
            Verdict(right)
            PrimaryButton(stringResource(Res.string.hifz_next), {
                answer(HifzAnswer(question, if (right) HifzStrength.STRONG else HifzStrength.WEAK))
            })
        }

        waiting -> {
            Unit
        }

        !revealed -> {
            PrimaryButton(stringResource(Res.string.hifz_reveal), reveal, icon = Res.drawable.ic_visibility)
        }

        spec.marking != null -> {
            ExamMarks { grade, prompts, openings -> answer(HifzAnswer(question, grade, prompts, openings)) }
        }

        else -> {
            Text(stringResource(Res.string.hifz_how_answer), style = MaterialTheme.typography.titleSmall)
            StrengthChoices(
                Grades,
                { it.gradeLabel },
                null,
                { answer(HifzAnswer(question, it)) },
                radio = false,
            )
        }
    }
}

/** Only whether the two were told apart: a word forgotten further on is a matter of the page, not of the pair. */
@Composable
private fun PairGrades(answer: (HifzStrength) -> Unit) =
    StrengthChoices(
        listOf(HifzStrength.STRONG, HifzStrength.FAIR),
        { if (it == HifzStrength.STRONG) Res.string.hifz_pair_right else Res.string.hifz_pair_mixed },
        null,
        { answer(if (it == HifzStrength.STRONG) it else HifzStrength.WEAK) },
        radio = false,
    )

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

/** @param repeats in how many other places the ayah asked about reads the same. */
@Composable
private fun instruction(
    question: HifzQuestion,
    spec: HifzTestSpec,
    rows: List<SearchableAyah>,
    repeats: Int,
): String {
    val row = rows[question.ayah]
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
            val other = rows[question.first]
            when {
                repeats > 1 -> stringResource(Res.string.hifz_ask_similar_same_all)
                repeats == 1 -> stringResource(Res.string.hifz_ask_similar_same)
                other.key.surah == row.key.surah -> stringResource(Res.string.hifz_ask_similar_first)
                else -> stringResource(Res.string.hifz_ask_similar, surahName(other.key.surah))
            }
        }
    }
}

/** An examiner's sheet: how often the reader was stopped, and how often told the words. */
@Composable
private fun ExamMarks(answer: (HifzStrength, Int, Int) -> Unit) {
    var prompts by rememberSaveable { mutableIntStateOf(0) }
    var openings by rememberSaveable { mutableIntStateOf(0) }
    HifzCard {
        CounterRow(Res.string.hifz_prompts, prompts) { prompts = it }
        CounterRow(Res.string.hifz_openings, openings) { openings = it }
    }
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PrimaryButton(
            stringResource(Res.string.hifz_next),
            {
                val clean = prompts == 0 && openings == 0
                answer(if (clean) HifzStrength.STRONG else HifzStrength.FAIR, prompts, openings)
            },
            Modifier.weight(1f).fillMaxHeight(),
        )
        SecondaryButton(
            stringResource(Res.string.hifz_gave_up),
            { answer(HifzStrength.LOST, prompts, openings) },
            Modifier.fillMaxHeight(),
        )
    }
}

@Composable
private fun CounterRow(
    label: StringResource,
    value: Int,
    change: (Int) -> Unit,
) {
    val name = stringResource(label)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        DockIcon(
            Res.drawable.ic_remove,
            stringResource(Res.string.hifz_less, name),
            { change(value - 1) },
            enabled = value > 0,
        )
        Text(
            value.toArabicIndicDigits(),
            Modifier.widthIn(min = 32.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleLargeEmphasized,
            textAlign = TextAlign.Center,
        )
        DockIcon(
            Res.drawable.ic_add,
            stringResource(Res.string.hifz_more, name),
            { change(value + 1) },
            enabled = value < MOST_FAULTS,
        )
    }
}

private const val MOST_FAULTS = 20
