package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.study.WordStudy
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.settings.PracticeReport
import com.haithamassoli.aywabayan.data.settings.ReportWarning
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.components.joinedShape
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Failure
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.recite_denied
import com.haithamassoli.aywabayan.ui.resources.recite_done
import com.haithamassoli.aywabayan.ui.resources.recite_empty
import com.haithamassoli.aywabayan.ui.resources.recite_error
import com.haithamassoli.aywabayan.ui.resources.recite_load_error
import com.haithamassoli.aywabayan.ui.resources.recite_mic_error
import com.haithamassoli.aywabayan.ui.resources.recite_no_notes
import com.haithamassoli.aywabayan.ui.resources.recite_notes
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Why a take or «تتبّع قراءتي» stopped, and another attempt. */
@Composable
internal fun FailureDialog(
    title: StringResource,
    failure: Failure?,
    retryLabel: StringResource,
    close: () -> Unit,
    retry: () -> Unit,
) {
    AppDialog(
        textContentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = close,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(failureMessage(failure))) },
        confirmButton = {
            TextButton(
                shapes = ButtonDefaults.shapes(),
                onClick = close,
            ) { Text(stringResource(Res.string.recite_done)) }
        },
        dismissButton = {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = retry) { Text(stringResource(retryLabel)) }
        },
    )
}

/** A saved result, opened again: its notes as they were kept, with nothing left to dismiss. */
@Composable
internal fun SavedReview(
    practice: Memorization,
    report: PracticeReport,
) {
    val notes = remember(report) { report.warnings.mapNotNull(ReportWarning::asWarning).sortedWith(WarningOrder) }
    val texts = rememberWordTexts(notes.map { it.word })
    LazyColumn(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        notesHeading(notes.size, report.ayahs > 0)
        itemsIndexed(notes) { index, note ->
            NoteCard(practice, note, texts[note.word], joinedShape(index, notes.size))
        }
    }
}

/** What the engine noted, or that it noted nothing, or that it did not know the recitation at all. */
private fun LazyListScope.notesHeading(
    notes: Int,
    recognized: Boolean,
) {
    item {
        if (notes > 0) {
            ReviewHeading(
                stringResource(Res.string.recite_notes, notes.toArabicIndicDigits()),
                Modifier.padding(bottom = 6.dp),
            )
        } else {
            Text(stringResource(if (recognized) Res.string.recite_no_notes else Res.string.recite_empty))
        }
    }
}

/** What heads a part of a review. */
@Composable
internal fun ReviewHeading(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        modifier.padding(horizontal = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMediumEmphasized.asHeading(),
    )
}

/** The words of a list; one whose text is not there shows by its place alone. */
@Composable
internal fun rememberWordTexts(words: List<WordRef>): Map<WordRef, String> {
    val study = koinInject<StudyRepository>()
    val texts by produceState(emptyMap(), words) {
        value = words.mapNotNull { word -> study.textOf(word)?.let { word to it } }.toMap()
    }
    return texts
}

private suspend fun StudyRepository.textOf(word: WordRef): String? =
    attemptOrNull({ word(word)?.let(WordStudy::text) }) {
        // The list still names the surah and the ayah; the word itself is only a convenience.
    }

private fun ReportWarning.asWarning(): Warning? {
    val key = AyahKey.parse(ayah) ?: return null
    return if (word < 1) null else Warning(WordRef(key, word), kind, false, slip, length)
}

/** In the order of the mushaf, not of the engine's decisions. */
internal val WarningOrder = compareBy<Warning>({ it.word.ayah }, { it.word.word })

private fun failureMessage(failure: Failure?) =
    when (failure) {
        Failure.DENIED -> Res.string.recite_denied
        Failure.MICROPHONE -> Res.string.recite_mic_error
        Failure.LOAD -> Res.string.recite_load_error
        else -> Res.string.recite_error
    }
