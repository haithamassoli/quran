package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzAnswer
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.HifzTest
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.core.hifz.ayahAt
import com.haithamassoli.aywabayan.core.hifz.hifzTest
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.JoinedRows
import com.haithamassoli.aywabayan.ui.designsystem.components.PrimaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.QuietButton
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SecondaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.SectionTitle
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.navigation.AyahLink
import com.haithamassoli.aywabayan.ui.reader.recitationPlace
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_finish
import com.haithamassoli.aywabayan.ui.resources.hifz_missed_one
import com.haithamassoli.aywabayan.ui.resources.hifz_openings
import com.haithamassoli.aywabayan.ui.resources.hifz_placed
import com.haithamassoli.aywabayan.ui.resources.hifz_placed_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_placed_next
import com.haithamassoli.aywabayan.ui.resources.hifz_placed_unsure
import com.haithamassoli.aywabayan.ui.resources.hifz_placed_unsure_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_prompts
import com.haithamassoli.aywabayan.ui.resources.hifz_result
import com.haithamassoli.aywabayan.ui.resources.hifz_result_count
import com.haithamassoli.aywabayan.ui.resources.hifz_result_done
import com.haithamassoli.aywabayan.ui.resources.hifz_result_dry
import com.haithamassoli.aywabayan.ui.resources.hifz_result_more
import com.haithamassoli.aywabayan.ui.resources.hifz_result_postponed
import com.haithamassoli.aywabayan.ui.resources.hifz_result_questions
import com.haithamassoli.aywabayan.ui.resources.hifz_result_right
import com.haithamassoli.aywabayan.ui.resources.hifz_retry_missed
import com.haithamassoli.aywabayan.ui.resources.hifz_right
import com.haithamassoli.aywabayan.ui.resources.hifz_score
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_refresh
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** What came of a test, each question of it, and where to go from here. */
@Composable
internal fun TestResult(
    spec: HifzTestSpec,
    run: HifzTestRun,
    savedAt: Long?,
    now: HifzNow,
    doors: HifzDoors,
    next: (HifzTestSpec) -> Unit,
) {
    val test =
        remember(run, savedAt) {
            hifzTest(spec.kind, spec.request, run.answers, at = savedAt ?: 0, now.today, spec.marking, spec.name)
        }
    val quiet = now.record.plan.quiet
    HifzPanes(
        stringResource(Res.string.hifz_result),
        doors.back,
        footFirst = true,
        foot = { AfterTest(spec, run, now, doors.back, next) },
        first = { Outcome(spec, run, test, now, before = savedAt != null && !quiet) },
        second = {
            SectionTitle(Res.string.hifz_result_questions)
            JoinedRows(run.answers) { answer, shape ->
                val ayah = ayahAt(if (answer.missed) answer.wrong.first() else answer.question.first)
                RoundRow(
                    recitationPlace(ayah),
                    outcome(answer, exam = spec.marking != null),
                    onClick = { doors.read(AyahLink(ayah)) },
                    shape = shape,
                    leading = { AnswerMark(answer) },
                )
            }
        },
    )
}

/** A choice is right or not, and nothing in between. In an exam it is what the examiner counted. */
@Composable
private fun outcome(
    answer: HifzAnswer,
    exam: Boolean,
): String {
    val counted =
        listOf(Res.string.hifz_prompts to answer.prompts, Res.string.hifz_openings to answer.openings)
            .filter { exam && answer.grade != HifzStrength.LOST && it.second > 0 }
            .map { (label, count) ->
                stringResource(Res.string.hifz_result_count, stringResource(label), count.toArabicIndicDigits())
            }
    return when {
        counted.isNotEmpty() -> counted.joinToString("، ")
        !answer.question.choosing -> stringResource(answer.grade.gradeLabel)
        else -> stringResource(answer.verdict)
    }
}

private val HifzAnswer.verdict: StringResource get() = if (missed) Res.string.hifz_missed_one else Res.string.hifz_right

@Composable
private fun AnswerMark(answer: HifzAnswer) {
    val right = !answer.missed
    val look = (if (right) HifzStrength.STRONG else HifzStrength.WEAK).look()
    Box(
        Modifier.size(44.dp).background(look.fill, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(if (right) Res.drawable.ic_check else Res.drawable.ic_study_close),
            // Beside a choice the words say it.
            stringResource(answer.verdict).takeUnless { answer.question.choosing },
            Modifier.size(22.dp),
            tint = look.ink,
        )
    }
}

@Composable
private fun Outcome(
    spec: HifzTestSpec,
    run: HifzTestRun,
    test: HifzTest,
    now: HifzNow,
    before: Boolean,
) {
    val placed = run.placed().takeIf { spec.kind == HifzTestKind.PLACEMENT }
    val quiet = now.record.plan.quiet
    val scheme = MaterialTheme.colorScheme
    RoundCard(Modifier.fadesIn(), color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer) {
        Text(headline(test, placed, spec.juz, quiet), style = MaterialTheme.typography.displayMediumEmphasized)
        Text(details(spec, test, placed, quiet), style = MaterialTheme.typography.titleMedium)
        val last = if (before) previousScore(now.record.tests, test) else null
        if (last != null) Text(last, style = MaterialTheme.typography.bodyLarge)
        if (run.waiting > 0) {
            Text(
                stringResource(Res.string.hifz_result_postponed, run.waiting.toArabicIndicDigits()),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        if (!spec.recorded && spec.again.isEmpty()) {
            Text(stringResource(Res.string.hifz_result_dry), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** The juz still to be placed, or what was missed once more, or other questions of the same test; always the way out. */
@Composable
private fun ColumnScope.AfterTest(
    spec: HifzTestSpec,
    run: HifzTestRun,
    now: HifzNow,
    back: () -> Unit,
    next: (HifzTestSpec) -> Unit,
) {
    val placing = spec.kind == HifzTestKind.PLACEMENT
    val following = if (placing) now.record.untestedJuzs().firstOrNull { it != spec.juz } else null
    val again = remember(run) { spec.retry(run) }
    val other = remember(spec) { spec.anew() }
    val finish = stringResource(Res.string.hifz_finish)
    if (following != null) {
        val name = juzName(following)
        PrimaryButton(stringResource(Res.string.hifz_placed_next, name), { next(placementOf(following)) })
        QuietButton(finish, back)
        return
    }
    if (again != null) {
        PrimaryButton(
            stringResource(Res.string.hifz_retry_missed),
            { next(again) },
            icon = Res.drawable.ic_refresh,
            large = true,
        )
    }
    if (again == null && other == null) {
        PrimaryButton(finish, back)
        return
    }
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val half = Modifier.weight(1f).fillMaxHeight()
        if (other != null) SecondaryButton(stringResource(Res.string.hifz_result_more), { next(other) }, half)
        if (again != null) SecondaryButton(finish, back, half) else PrimaryButton(finish, back, half)
    }
}

@Composable
private fun headline(
    test: HifzTest,
    placed: HifzStrength?,
    juz: Int?,
    quiet: Boolean,
): String =
    when {
        placed != null && juz != null -> {
            stringResource(Res.string.hifz_placed, juzName(juz), stringResource(placed.label))
        }

        // Neither strong nor weak by so few questions: the reader is told so, not given a score for it.
        test.kind == HifzTestKind.PLACEMENT -> {
            stringResource(Res.string.hifz_placed_unsure)
        }

        quiet -> {
            stringResource(Res.string.hifz_result_done)
        }

        else -> {
            stringResource(Res.string.hifz_score, test.score.toArabicIndicDigits())
        }
    }

@Composable
private fun details(
    spec: HifzTestSpec,
    test: HifzTest,
    placed: HifzStrength?,
    quiet: Boolean,
): String =
    when {
        placed != null -> {
            stringResource(Res.string.hifz_placed_hint)
        }

        spec.kind == HifzTestKind.PLACEMENT -> {
            stringResource(Res.string.hifz_placed_unsure_hint)
        }

        quiet -> {
            testTitle(spec)
        }

        else -> {
            stringResource(
                Res.string.hifz_result_right,
                test.right.toArabicIndicDigits(),
                test.asked.toArabicIndicDigits(),
            )
        }
    }
