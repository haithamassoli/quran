package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzTestKind
import com.haithamassoli.aywabayan.ui.designsystem.SystemBack
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_history_line
import com.haithamassoli.aywabayan.ui.resources.hifz_kind_similar
import com.haithamassoli.aywabayan.ui.resources.hifz_leave
import com.haithamassoli.aywabayan.ui.resources.hifz_leave_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_leave_title
import com.haithamassoli.aywabayan.ui.resources.hifz_no_questions
import com.haithamassoli.aywabayan.ui.resources.hifz_no_texts
import com.haithamassoli.aywabayan.ui.resources.hifz_retry_missed
import com.haithamassoli.aywabayan.ui.resources.hifz_stay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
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
    val finished = test.finished
    val underway = run != null && run.answers.isNotEmpty() && !finished
    SystemBack({ leaving = true }.takeIf { underway })
    val back = { if (underway) leaving = true else doors.back() }
    val savedAt =
        saveOnce(spec, run.takeIf { finished && spec.recorded && spec.again.isEmpty() }, now, viewModel.changes)
    val voice = rememberTestVoice(viewModel)
    when {
        test.failed -> Explained(spec, doors.back, Res.string.hifz_no_texts)
        run?.questions?.isEmpty() == true -> Explained(spec, doors.back, Res.string.hifz_no_questions)
        run != null && now != null && finished -> TestResult(spec, run, savedAt, now, doors, next)
        else -> Asking(spec, test, voice, back)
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

/** The question now, or a sign that it is on its way: an open test makes more of them as they run out. */
@Composable
private fun Asking(
    spec: HifzTestSpec,
    test: TestProgress,
    voice: TestVoice?,
    back: () -> Unit,
) {
    val run = test.run
    val texts = test.rows
    val question = run?.question
    if (question == null || texts == null || voice == null) {
        HifzScaffold(testTitle(spec), back) { CircularProgressIndicator() }
        return
    }
    key(run.answers.size, run.postponed) { QuestionPage(spec, test, question, texts, voice, back) }
}

/** `null` until the reader's choices have been read. */
@Composable
private fun rememberTestVoice(viewModel: HifzViewModel): TestVoice? {
    val options = viewModel.voiceOptions.collectAsStateWithLifecycle(null).value
    // Once: the choices are the reader's elsewhere, and a new voice would throw away the take that is running.
    val voice =
        remember(options == null) {
            options?.let { TestVoice(it.recitationIntroduced, it.vibration, viewModel::introduceVoice) }
        }
    if (voice != null) TestVoiceHost(voice)
    return voice
}

/**
 * Records a finished test, and the ayahs missed in it as weak spots, when its last answer is in: turning the phone on
 * the result must not count it twice.
 *
 * @return when it was recorded, to tell this test from the ones before it.
 */
@Composable
private fun saveOnce(
    spec: HifzTestSpec,
    finished: HifzTestRun?,
    now: HifzNow?,
    changes: HifzChanges,
): Long? {
    var kept by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(finished == null, now == null) {
        if (finished == null || now == null || kept != null) return@LaunchedEffect
        val at = changes.now()
        kept = at
        changes.finish(finished.commands(spec, now.record, at, now.today, now.kept))
    }
    return kept
}

@Composable
private fun Explained(
    spec: HifzTestSpec,
    back: () -> Unit,
    why: StringResource,
) {
    HifzScaffold(testTitle(spec), back) {
        RoundCard { Text(stringResource(why), style = MaterialTheme.typography.bodyLarge) }
    }
}

@Composable
internal fun testTitle(spec: HifzTestSpec): String {
    val juz = spec.juz
    return when {
        spec.again.isNotEmpty() -> stringResource(Res.string.hifz_retry_missed)
        spec.name != null -> spec.name
        juz != null && spec.kind == HifzTestKind.JUZ -> juzName(juz)
        juz != null -> stringResource(Res.string.hifz_history_line, stringResource(spec.kind.title), juzName(juz))
        spec.aboutSimilar -> stringResource(Res.string.hifz_kind_similar)
        else -> stringResource(spec.kind.title)
    }
}

private val HifzTestSpec.aboutSimilar: Boolean get() = request.kinds == listOf(HifzQuestionKind.SIMILAR)
