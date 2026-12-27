package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.haithamassoli.aywabayan.core.hifz.HifzHeard
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.reader.FailureDialog
import com.haithamassoli.aywabayan.ui.reader.KeepScreenAwake
import com.haithamassoli.aywabayan.ui.reader.MicrophoneTile
import com.haithamassoli.aywabayan.ui.reader.RecitationDialog
import com.haithamassoli.aywabayan.ui.reader.rememberReciter
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.follow_voice_privacy
import com.haithamassoli.aywabayan.ui.resources.follow_voice_retry
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_change
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_done
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_follows
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_heard
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_intro
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_listens
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_marked
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_say
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_stop
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_stop_first
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_tell
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_told
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_unheard
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_unheard_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_answer_unmarked
import com.haithamassoli.aywabayan.ui.resources.ic_study_stop
import com.haithamassoli.aywabayan.ui.resources.recite_cancel
import com.haithamassoli.aywabayan.ui.resources.recite_finishing
import com.haithamassoli.aywabayan.ui.resources.recite_loading
import com.haithamassoli.aywabayan.ui.resources.recite_preparing
import org.jetbrains.compose.resources.stringResource

/**
 * The engine of a test, from its first recited answer until the test is left: read again for each question it would
 * keep the reader waiting, and leaving releases the microphone and the model.
 */
@Composable
internal fun TestVoiceHost(voice: TestVoice) {
    if (!voice.wanted) return
    val engine = rememberReciter()
    DisposableEffect(voice, engine) {
        voice.engine = engine
        onDispose { voice.engine = null }
    }
}

/** What a take needs around it: its start, its explanation the first time, its failure, and its end. */
@Composable
internal fun AnswerTakeHost(
    take: AnswerTake,
    voice: TestVoice,
) {
    DisposableEffect(take) { onDispose(take::cancel) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (take.running) take.cancel() }
    LaunchedEffect(take, take.phase, voice.engine) { voice.engine?.let(take::start) }
    // Minutes can pass without a touch.
    if (take.running) KeepScreenAwake()
    when (take.phase) {
        AnswerTake.Phase.INTRO -> {
            RecitationDialog(
                close = take::cancel,
                start = take::accept,
                title = Res.string.hifz_answer_say,
                privacy = Res.string.follow_voice_privacy,
                startLabel = Res.string.hifz_answer_say,
            ) { Text(stringResource(Res.string.hifz_answer_intro)) }
        }

        AnswerTake.Phase.FAILED -> {
            FailureDialog(
                Res.string.hifz_answer_say,
                take.failure,
                Res.string.follow_voice_retry,
                take::cancel,
                take::request,
            )
        }

        else -> {
            Unit
        }
    }
}

/** While the microphone listens: one large sign that it does, what it is doing, and in an exam where it stopped. */
@Composable
internal fun ListeningAnswer(
    take: AnswerTake,
    words: AnswerWords,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fadesIn().fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        MicrophoneTile(
            take.phase == AnswerTake.Phase.LISTENING,
            ListeningTile,
            scheme.primaryContainer,
            scheme.onPrimaryContainer,
        )
        Text(
            listeningStatus(take),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleLargeEmphasized,
            textAlign = TextAlign.Center,
        )
    }
    val stopped = take.stopped
    val told = take.told?.let(words::placeOf)
    when {
        stopped != null -> {
            ExamStop(stopped, words, take::tell)
        }

        told != null -> {
            Quiet(stringResource(Res.string.hifz_answer_told))
            QuranCard(words.text(told))
        }
    }
}

@Composable
private fun listeningStatus(take: AnswerTake): String {
    val percent = (take.progress * PERCENT).toInt()
    return when (take.phase) {
        AnswerTake.Phase.LISTENING -> {
            stringResource(if (take.recognized) Res.string.hifz_answer_follows else Res.string.hifz_answer_listens)
        }

        AnswerTake.Phase.FINISHING -> {
            stringResource(Res.string.recite_finishing)
        }

        else -> {
            if (percent in 1 until PERCENT) {
                stringResource(Res.string.recite_loading, percent.toArabicIndicDigits())
            } else {
                stringResource(Res.string.recite_preparing)
            }
        }
    }
}

/** The exam waits: the words before the mistake say where to go back to, and never what comes after them. */
@Composable
private fun ExamStop(
    place: Int,
    words: AnswerWords,
    tell: () -> Unit,
) {
    val look = HifzStrength.WEAK.look()
    HifzCard(Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, color = look.fill) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (place == 0) Res.string.hifz_answer_stop_first else Res.string.hifz_answer_stop),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            TextButton(onClick = tell) { Text(stringResource(Res.string.hifz_answer_tell)) }
        }
        if (place > 0) QuranText(words.before(place), Modifier.fillMaxWidth())
    }
}

@Composable
internal fun ColumnScope.ListeningFoot(take: AnswerTake) {
    PrimaryButton(
        stringResource(Res.string.hifz_answer_done),
        take::finish,
        enabled = take.phase == AnswerTake.Phase.LISTENING,
        large = true,
        icon = Res.drawable.ic_study_stop,
    )
    QuietButton(stringResource(Res.string.recite_cancel), take::cancel)
}

/** Nothing of the answer was heard: another attempt, and no mistake. */
@Composable
internal fun UnheardAnswer() {
    HifzCard(Modifier.fadesIn().semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(stringResource(Res.string.hifz_answer_unheard), style = MaterialTheme.typography.titleMediumEmphasized)
        Hint(stringResource(Res.string.hifz_answer_unheard_hint))
    }
}

/** What the microphone makes of the answer, for the reader to confirm by going on or to [change]. */
@Composable
internal fun HeardGrade(
    grade: HifzStrength,
    change: () -> Unit,
) {
    val look = grade.look()
    HifzCard(Modifier.fadesIn().semantics { liveRegion = LiveRegionMode.Polite }, color = look.fill) {
        HeardLine(stringResource(grade.gradeLabel), look) {
            TextButton(onClick = change) { Text(stringResource(Res.string.hifz_answer_change)) }
        }
    }
}

/** What the marks in the answer mean, where it has any. */
@Composable
internal fun HeardLegend(
    heard: HifzHeard,
    words: AnswerWords,
) {
    val says =
        listOf(
            stringResource(Res.string.hifz_answer_marked) to heard.faults,
            stringResource(Res.string.hifz_answer_unmarked) to heard.unheard,
        ).filter { (_, places) -> places.isNotEmpty() }
    if (says.isEmpty()) return
    // A screen reader does not tell how a word looks.
    val spoken =
        says.joinToString(
            " ",
        ) { (text, places) -> "$text ${places.joinToString("، ", transform = words::text)}." }
    Hint(
        says.joinToString(" ") { (text) -> text },
        Modifier.padding(horizontal = 4.dp).semantics { contentDescription = spoken },
    )
}

@Composable
private fun HeardLine(
    text: String,
    look: StrengthLook,
    action: @Composable () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        StrengthMark(look)
        Column(Modifier.weight(1f)) {
            Hint(stringResource(Res.string.hifz_answer_heard))
            Text(text, style = MaterialTheme.typography.titleLargeEmphasized)
        }
        action()
    }
}

private val ListeningTile = 148.dp
private const val PERCENT = 100
