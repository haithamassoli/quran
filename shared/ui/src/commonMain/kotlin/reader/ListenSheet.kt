package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.practice.reciterIds
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.components.Choice
import com.haithamassoli.aywabayan.ui.designsystem.components.NumberRangeFields
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listen_abdulbasit
import com.haithamassoli.aywabayan.ui.resources.listen_alafasy
import com.haithamassoli.aywabayan.ui.resources.listen_each
import com.haithamassoli.aywabayan.ui.resources.listen_edit
import com.haithamassoli.aywabayan.ui.resources.listen_finish
import com.haithamassoli.aywabayan.ui.resources.listen_from
import com.haithamassoli.aywabayan.ui.resources.listen_gap
import com.haithamassoli.aywabayan.ui.resources.listen_hide
import com.haithamassoli.aywabayan.ui.resources.listen_husary
import com.haithamassoli.aywabayan.ui.resources.listen_minshawi
import com.haithamassoli.aywabayan.ui.resources.listen_network
import com.haithamassoli.aywabayan.ui.resources.listen_pause
import com.haithamassoli.aywabayan.ui.resources.listen_progress
import com.haithamassoli.aywabayan.ui.resources.listen_range
import com.haithamassoli.aywabayan.ui.resources.listen_reader
import com.haithamassoli.aywabayan.ui.resources.listen_recite
import com.haithamassoli.aywabayan.ui.resources.listen_resume
import com.haithamassoli.aywabayan.ui.resources.listen_rounds
import com.haithamassoli.aywabayan.ui.resources.listen_shuraym
import com.haithamassoli.aywabayan.ui.resources.listen_start
import com.haithamassoli.aywabayan.ui.resources.listen_sudais
import com.haithamassoli.aywabayan.ui.resources.listen_title
import com.haithamassoli.aywabayan.ui.resources.listen_to
import com.haithamassoli.aywabayan.ui.resources.listen_wait
import com.haithamassoli.aywabayan.ui.resources.pack_retry
import com.haithamassoli.aywabayan.ui.resources.recite_privacy
import com.haithamassoli.aywabayan.ui.resources.recite_surah
import com.haithamassoli.aywabayan.ui.resources.study_audio_failed
import com.haithamassoli.aywabayan.ui.study.AyahCard
import com.haithamassoli.aywabayan.ui.study.panel.createWordAudioPlayer
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** The selection survives stopping and restarting playback in this sheet. The microphone is opt-in at the end. */
@Composable
internal fun ListenSheet(
    practice: Memorization,
    close: () -> Unit,
    recite: (Passage) -> Unit,
) {
    var options by remember {
        mutableStateOf(ListenOptions(practice.recitation.passages.firstOrNull() ?: Passage(1, 1, 1)))
    }
    var session by remember { mutableStateOf<ListenSession?>(null) }
    PracticeSheet(Res.string.listen_title, close) {
        val player = session
        Column(
            Modifier.fadesInOn(player != null).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (player == null) {
                ListenSetup(options, { options = it }) {
                    options = it
                    session = ListenSession(it)
                }
            } else {
                ListenPlayer(player, recite)
                TextButton(onClick = { session = null }) { Text(stringResource(Res.string.listen_edit)) }
            }
        }
    }
}

@Composable
private fun ColumnScope.ListenSetup(
    options: ListenOptions,
    change: (ListenOptions) -> Unit,
    start: (ListenOptions) -> Unit,
) {
    val range = options.passage
    val surah = Surahs.all[range.surah - 1]
    val first = key(range.surah) { rememberTextFieldState(range.from.toArabicIndicDigits()) }
    val last = key(range.surah) { rememberTextFieldState(range.to.toArabicIndicDigits()) }
    val from = practiceNumber(first.text, surah.ayahCount) ?: 0
    val to = practiceNumber(last.text, surah.ayahCount) ?: 0
    val valid = from > 0 && to >= from
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(Res.string.listen_reader), Modifier.weight(1f))
        Choice(options.reciter, reciterIds(), { stringResource(reciterLabel(it)) }) {
            change(options.copy(reciter = it))
        }
    }
    Choice(surah, Surahs.all, { stringResource(Res.string.recite_surah, it.nameArabic) }) {
        change(options.copy(passage = Passage(it.number, 1, minOf(it.ayahCount, FIRST_LESSON))))
    }
    NumberRangeFields(first, Res.string.listen_from, last, Res.string.listen_to)
    if (!valid) {
        Text(
            stringResource(Res.string.listen_range, surah.ayahCount.toArabicIndicDigits()),
            color = MaterialTheme.colorScheme.error,
        )
    }
    NumberChoice(Res.string.listen_each, options.each, 1..MAX_REPEAT) { change(options.copy(each = it)) }
    NumberChoice(Res.string.listen_rounds, options.rounds, 1..MAX_REPEAT) { change(options.copy(rounds = it)) }
    NumberChoice(Res.string.listen_gap, options.gap, 0..MAX_GAP) { change(options.copy(gap = it)) }
    Row(
        Modifier.fillMaxWidth().toggleable(options.hide, role = Role.Switch) { change(options.copy(hide = it)) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(Res.string.listen_hide), Modifier.weight(1f))
        Switch(checked = options.hide, onCheckedChange = null)
    }
    Text(stringResource(Res.string.listen_network), style = MaterialTheme.typography.bodySmall)
    Button(
        onClick = { start(options.copy(passage = range.copy(from = from, to = to))) },
        enabled = valid,
        modifier = Modifier.fillMaxWidth(),
    ) { Text(stringResource(Res.string.listen_start)) }
}

@Composable
private fun ColumnScope.ListenPlayer(
    session: ListenSession,
    recite: (Passage) -> Unit,
) {
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { session.paused = true }
    // A stopped activity may not recompose until it becomes visible again. Release the clip on stop itself.
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(session, session.paused, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (!session.paused) session.play(::createWordAudioPlayer)
        }
    }
    val options = session.options
    val step = session.step
    Text(stringResource(reciterLabel(options.reciter)), style = MaterialTheme.typography.titleMedium)
    if (step == null) {
        Text(stringResource(Res.string.listen_finish))
        Text(stringResource(Res.string.recite_privacy), style = MaterialTheme.typography.bodySmall)
        Button(onClick = { recite(options.passage) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.listen_recite))
        }
    } else {
        val ayah = AyahKey(options.passage.surah, step.ayah)
        Text(recitationPlace(ayah))
        Text(
            stringResource(
                Res.string.listen_progress,
                step.repetition.toArabicIndicDigits(),
                options.each.toArabicIndicDigits(),
                step.round.toArabicIndicDigits(),
                options.rounds.toArabicIndicDigits(),
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        key(ayah) { ListenText(ayah, if (options.hide) step.visibleFraction else 1.0) }
        ListenActions(session)
    }
}

@Composable
private fun ColumnScope.ListenActions(session: ListenSession) {
    when {
        session.failed -> Text(stringResource(Res.string.study_audio_failed), color = MaterialTheme.colorScheme.error)
        session.waiting -> Text(stringResource(Res.string.listen_wait))
        session.loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    val label =
        when {
            session.failed -> Res.string.pack_retry
            session.paused -> Res.string.listen_resume
            else -> Res.string.listen_pause
        }
    Button(onClick = { session.paused = !session.paused }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(label))
    }
}

@Composable
private fun ListenText(
    ayah: AyahKey,
    fraction: Double,
) {
    val study = koinInject<StudyRepository>()
    val logger = koinInject<Logger>()
    val text by produceState<String?>(null, ayah) {
        value = logger.loadOrNull("listening prompt") { study.ayah(ayah)?.textUthmani }
    }
    text?.let {
        AyahCard(
            listeningPrompt(it, fraction),
            ayah,
            Modifier.fadesIn().heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
        )
    }
}

internal fun reciterLabel(id: String): StringResource =
    when (id) {
        "husary" -> Res.string.listen_husary
        "minshawi" -> Res.string.listen_minshawi
        "alafasy" -> Res.string.listen_alafasy
        "abdulbasit" -> Res.string.listen_abdulbasit
        "sudais" -> Res.string.listen_sudais
        "shuraym" -> Res.string.listen_shuraym
        else -> error("Missing reciter label for $id")
    }

private const val FIRST_LESSON = 5
private const val MAX_REPEAT = 10
private const val MAX_GAP = 10
