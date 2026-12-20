package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.settings.PracticeReport
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Failure
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.recite
import com.haithamassoli.aywabayan.ui.resources.recite_denied
import com.haithamassoli.aywabayan.ui.resources.recite_done
import com.haithamassoli.aywabayan.ui.resources.recite_empty
import com.haithamassoli.aywabayan.ui.resources.recite_error
import com.haithamassoli.aywabayan.ui.resources.recite_load_error
import com.haithamassoli.aywabayan.ui.resources.recite_mic_error
import com.haithamassoli.aywabayan.ui.resources.recite_no_notes
import com.haithamassoli.aywabayan.ui.resources.recite_note
import com.haithamassoli.aywabayan.ui.resources.recite_notes
import com.haithamassoli.aywabayan.ui.resources.recite_retry
import com.haithamassoli.aywabayan.ui.resources.recite_similar_review
import com.haithamassoli.aywabayan.ui.resources.report_confirm
import com.haithamassoli.aywabayan.ui.resources.report_confirmed
import com.haithamassoli.aywabayan.ui.study.AyahCard
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
internal fun FailureDialog(state: Recitation) {
    AlertDialog(
        textContentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = state::close,
        title = { Text(stringResource(Res.string.recite)) },
        text = {
            Text(stringResource(failureMessage(state.failure)))
        },
        confirmButton = {
            TextButton(
                shapes = ButtonDefaults.shapes(),
                onClick = state::close,
            ) { Text(stringResource(Res.string.recite_done)) }
        },
        dismissButton = {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = {
                state.close()
                state.choose()
            }) { Text(stringResource(Res.string.recite_retry)) }
        },
    )
}

/** Confirmed voice notes and possible matches are deliberately reviewed separately. */
@Composable
internal fun Review(
    practice: Memorization,
    report: PracticeReport,
) {
    val study = koinInject<StudyRepository>()
    val notes =
        remember(report) {
            report.warnings
                .mapNotNull { entry ->
                    val key = AyahKey.parse(entry.ayah) ?: return@mapNotNull null
                    if (entry.word < 1) return@mapNotNull null
                    Warning(WordRef(key, entry.word), entry.kind, false)
                }.sortedWith(compareBy({ it.word.ayah }, { it.word.word }))
        }
    val texts by produceState(emptyMap<WordRef, String>(), report) {
        value = notes.mapNotNull { note -> study.textOf(note.word)?.let { note.word to it } }.toMap()
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            when {
                notes.isNotEmpty() -> Text(stringResource(Res.string.recite_notes, notes.size.toArabicIndicDigits()))
                report.ayahs == 0 -> Text(stringResource(Res.string.recite_empty))
                else -> Text(stringResource(Res.string.recite_no_notes))
            }
        }
        items(notes) { note ->
            texts[note.word]?.let { Text(it, style = MaterialTheme.typography.titleLarge) }
            Text(
                stringResource(
                    Res.string.recite_note,
                    recitationPlace(note.word.ayah),
                    note.word.word.toArabicIndicDigits(),
                    stringResource(warningLabel(note.kind)),
                ),
            )
            ConfirmSpot(practice, note.word.toString())
        }
        if (report.ambiguous.isNotEmpty()) {
            item {
                Text(
                    stringResource(Res.string.recite_similar_review),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            items(report.ambiguous.mapNotNull(AyahKey::parse)) {
                SimilarAyah(it, study)
                ConfirmSpot(practice, it.toString())
            }
        }
    }
}

@Composable
private fun SimilarAyah(
    key: AyahKey,
    study: StudyRepository,
) {
    val logger = koinInject<Logger>()
    val text by produceState<String?>(null, key) {
        value = logger.loadOrNull("text of $key") { study.ayah(key)?.textUthmani }
    }
    Text(recitationPlace(key), color = AyWaBayanThemeTokens.colors.tint)
    text?.let { AyahCard(it, key) }
}

internal fun failureMessage(failure: Failure?) =
    when (failure) {
        Failure.DENIED -> Res.string.recite_denied
        Failure.MICROPHONE -> Res.string.recite_mic_error
        Failure.LOAD -> Res.string.recite_load_error
        else -> Res.string.recite_error
    }

@Composable
private fun ConfirmSpot(
    practice: Memorization,
    key: String,
) {
    val confirmed = key in practice.options.review.confirmed
    TextButton(onClick = { practice.confirmSpot(key) }, enabled = !confirmed) {
        Text(stringResource(if (confirmed) Res.string.report_confirmed else Res.string.report_confirm))
    }
}
