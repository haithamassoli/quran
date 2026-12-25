package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.hifz.HifzAnswer
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.HifzTest
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.core.hifz.hifzDeck
import com.haithamassoli.aywabayan.core.hifz.hifzTest
import com.haithamassoli.aywabayan.core.hifz.placementRounds
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.search.SimilarTable
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.search.SearchRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_finish
import com.haithamassoli.aywabayan.ui.resources.hifz_history_line
import com.haithamassoli.aywabayan.ui.resources.hifz_juz
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_similar
import com.haithamassoli.aywabayan.ui.resources.hifz_leave
import com.haithamassoli.aywabayan.ui.resources.hifz_leave_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_leave_title
import com.haithamassoli.aywabayan.ui.resources.hifz_no_questions
import com.haithamassoli.aywabayan.ui.resources.hifz_no_texts
import com.haithamassoli.aywabayan.ui.resources.hifz_placed
import com.haithamassoli.aywabayan.ui.resources.hifz_placed_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_placed_next
import com.haithamassoli.aywabayan.ui.resources.hifz_placed_unsure
import com.haithamassoli.aywabayan.ui.resources.hifz_placed_unsure_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_result
import com.haithamassoli.aywabayan.ui.resources.hifz_result_done
import com.haithamassoli.aywabayan.ui.resources.hifz_result_right
import com.haithamassoli.aywabayan.ui.resources.hifz_score
import com.haithamassoli.aywabayan.ui.resources.hifz_stay
import com.haithamassoli.aywabayan.ui.similar.SimilarTables
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** One question after another, then what came of them. Nothing is saved of a test that is left in the middle. */
@Composable
internal fun TestScreen(
    spec: HifzTestSpec,
    doors: HifzDoors,
    next: (HifzTestSpec) -> Unit,
    viewModel: HifzViewModel = koinViewModel(),
) {
    val now = viewModel.state.collectAsStateWithLifecycle().value
    val test = rememberTestProgress(spec, now?.record)
    val run = test.run
    var leaving by rememberSaveable { mutableStateOf(false) }
    val finished = run?.finished(spec.kind) == true
    val underway = run != null && run.answers.isNotEmpty() && !finished
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = underway,
        onBackCompleted = { leaving = true },
    )
    val back = { if (underway) leaving = true else doors.back() }
    SaveOnce(spec, run.takeIf { finished }, now, viewModel.changes)
    val texts = test.rows
    val question = run?.question
    when {
        test.failed -> {
            Explained(spec, doors.back, Res.string.hifz_no_texts)
        }

        run == null || texts == null || now == null -> {
            HifzScaffold(testTitle(spec), back) { CircularProgressIndicator() }
        }

        run.questions.isEmpty() -> {
            Explained(spec, doors.back, Res.string.hifz_no_questions)
        }

        finished -> {
            TestResult(spec, run, now, doors, next)
        }

        question != null -> {
            key(run.answers.size) {
                QuestionPage(spec, run, question, texts, test.similar, back, test::answer)
            }
        }
    }
    if (leaving) {
        ConfirmDialog(
            stringResource(Res.string.hifz_leave_title),
            stringResource(Res.string.hifz_leave_hint),
            stringResource(Res.string.hifz_leave),
            stringResource(Res.string.hifz_stay),
            { leaving = false },
            doors.back,
        )
    }
}

/** The ayahs a test asks about and how far it has come, kept as text so that it survives the process. */
@Stable
private class TestProgress(
    private val saved: MutableState<String?>,
) {
    var rows by mutableStateOf<List<SearchableAyah>?>(null)

    /** `null` when it cannot be read: the pairs then come from the wording alone. */
    var similar by mutableStateOf<SimilarTable?>(null)
    var failed by mutableStateOf(false)
    val run by derivedStateOf { saved.value?.let { Json.decodeFromString<HifzTestRun>(it) } }

    fun begin(questions: List<HifzQuestion>) {
        saved.value = Json.encodeToString(HifzTestRun(questions))
    }

    fun answer(answer: HifzAnswer) {
        val now = run ?: return
        saved.value = Json.encodeToString(now.copy(answers = now.answers + answer))
    }
}

@Composable
private fun rememberTestProgress(
    spec: HifzTestSpec,
    record: HifzRecord?,
): TestProgress {
    val search = koinInject<SearchRepository>()
    val logger = koinInject<Logger>()
    val tables = koinInject<SimilarTables>()
    val saved = rememberSaveable { mutableStateOf<String?>(null) }
    val progress = remember { TestProgress(saved) }
    LaunchedEffect(progress) {
        // Before the ayahs, which begin the test. No other question needs it, and it is long.
        if (HifzQuestionKind.SIMILAR in spec.request.kinds) progress.similar = tables.load()
        progress.rows = logger.loadOrNull("the ayahs to ask about") { search.searchableAyahs() }
        progress.failed = progress.rows == null
    }
    LaunchedEffect(progress.rows, record == null) {
        val rows = progress.rows
        if (rows == null || record == null || progress.run != null) return@LaunchedEffect
        val texts = rows.map { it.text }
        progress.begin(
            withContext(Dispatchers.Default) {
                val deck = hifzDeck(record, spec.request, texts, similar = progress.similar)
                if (spec.kind == HifzTestKind.PLACEMENT) placementRounds(deck) else deck
            },
        )
    }
    return progress
}

/**
 * Records a finished test, and the ayahs missed in it as weak spots, when its last answer is in: turning the phone on
 * the result must not count it twice.
 */
@Composable
private fun SaveOnce(
    spec: HifzTestSpec,
    finished: HifzTestRun?,
    now: HifzNow?,
    changes: HifzChanges,
) {
    var kept by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(finished == null, now == null) {
        if (finished == null || now == null || kept) return@LaunchedEffect
        kept = true
        changes.finish(finished.commands(spec, now.record, changes.now(), now.today, now.kept))
    }
}

@Composable
private fun Explained(
    spec: HifzTestSpec,
    back: () -> Unit,
    why: StringResource,
) {
    HifzScaffold(testTitle(spec), back) {
        HifzCard { Text(stringResource(why), style = MaterialTheme.typography.bodyLarge) }
    }
}

@Composable
internal fun testTitle(spec: HifzTestSpec): String =
    spec.juz?.let {
        stringResource(
            Res.string.hifz_history_line,
            stringResource(spec.kind.title),
            stringResource(Res.string.hifz_juz, it.toArabicIndicDigits()),
        )
    } ?: stringResource(if (spec.aboutSimilar) Res.string.hifz_kind_similar else spec.kind.title)

private val HifzTestSpec.aboutSimilar: Boolean get() = request.kinds == listOf(HifzQuestionKind.SIMILAR)

@Composable
private fun TestResult(
    spec: HifzTestSpec,
    run: HifzTestRun,
    now: HifzNow,
    doors: HifzDoors,
    next: (HifzTestSpec) -> Unit,
) {
    val test = remember(run) { hifzTest(spec.kind, spec.request, run.answers, at = 0, now.today, spec.marking) }
    val placed = run.placed().takeIf { spec.kind == HifzTestKind.PLACEMENT }
    val juz = spec.juz
    val quiet = now.record.plan.quiet
    val scheme = MaterialTheme.colorScheme
    val following =
        if (spec.kind !=
            HifzTestKind.PLACEMENT
        ) {
            null
        } else {
            now.record.untestedJuzs().firstOrNull { it != juz }
        }
    HifzScaffold(
        stringResource(Res.string.hifz_result),
        doors.back,
        foot = {
            if (following != null) {
                val name = stringResource(Res.string.hifz_juz, following.toArabicIndicDigits())
                PrimaryButton(stringResource(Res.string.hifz_placed_next, name), { next(placementOf(following)) })
                SecondaryButton(stringResource(Res.string.hifz_finish), doors.back, Modifier.fillMaxWidth())
            } else {
                PrimaryButton(stringResource(Res.string.hifz_finish), doors.back)
            }
        },
    ) {
        HifzCard(color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer) {
            Text(
                headline(test, placed, juz, quiet),
                style = MaterialTheme.typography.displaySmallEmphasized,
            )
            Text(
                details(spec, test, placed, quiet),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        Missed(test, doors)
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
            stringResource(
                Res.string.hifz_placed,
                stringResource(Res.string.hifz_juz, juz.toArabicIndicDigits()),
                stringResource(placed.label),
            )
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
