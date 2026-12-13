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
import androidx.compose.ui.unit.dp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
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
import com.haithamassoli.aywabayan.ui.resources.recite_review
import com.haithamassoli.aywabayan.ui.resources.recite_similar_review
import com.haithamassoli.aywabayan.ui.study.AyahCard
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Keep the take's confirmed notes separate from places that sounded alike while acquiring a lock. */
@Composable
internal fun ResultDialog(
    state: Recitation,
    failed: Boolean,
) {
    val title = if (failed) Res.string.recite else Res.string.recite_review
    AlertDialog(
        textContentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = state::close,
        title = { Text(stringResource(title)) },
        text = {
            if (failed) {
                Text(stringResource(failureMessage(state.failure)))
            } else {
                Review(state)
            }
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

@Composable
private fun Review(state: Recitation) {
    val study = koinInject<StudyRepository>()
    val notes = state.warnings.values.sortedWith(compareBy({ it.word.ayah }, { it.word.word }))
    val texts by produceState(emptyMap<WordRef, String>(), state.flagged) {
        value = state.flagged.mapNotNull { word -> study.textOf(word)?.let { word to it } }.toMap()
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            when {
                notes.isNotEmpty() -> Text(stringResource(Res.string.recite_notes, notes.size.toArabicIndicDigits()))
                !state.recognized -> Text(stringResource(Res.string.recite_empty))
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
        }
        if (state.similar.isNotEmpty()) {
            item {
                Text(
                    stringResource(Res.string.recite_similar_review),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            items(state.similar) { SimilarAyah(it, study) }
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

private fun failureMessage(failure: Failure?) =
    when (failure) {
        Failure.DENIED -> Res.string.recite_denied
        Failure.MICROPHONE -> Res.string.recite_mic_error
        Failure.LOAD -> Res.string.recite_load_error
        else -> Res.string.recite_error
    }
