package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.settings.PracticeReport
import com.haithamassoli.aywabayan.data.settings.ReportWarning
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.designsystem.theme.asQuranWord
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Failure
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.note_dismiss
import com.haithamassoli.aywabayan.ui.resources.note_dismissed
import com.haithamassoli.aywabayan.ui.resources.note_restore
import com.haithamassoli.aywabayan.ui.resources.recite_denied
import com.haithamassoli.aywabayan.ui.resources.recite_done
import com.haithamassoli.aywabayan.ui.resources.recite_empty
import com.haithamassoli.aywabayan.ui.resources.recite_error
import com.haithamassoli.aywabayan.ui.resources.recite_load_error
import com.haithamassoli.aywabayan.ui.resources.recite_mic_error
import com.haithamassoli.aywabayan.ui.resources.recite_no_notes
import com.haithamassoli.aywabayan.ui.resources.recite_notes
import com.haithamassoli.aywabayan.ui.resources.recite_similar_review
import com.haithamassoli.aywabayan.ui.resources.report_confirm
import com.haithamassoli.aywabayan.ui.resources.report_confirmed
import com.haithamassoli.aywabayan.ui.study.AyahCard
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Why a take or «تتبّع التلاوة» stopped, and another attempt. */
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
    val texts = rememberWordTexts(notes)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        notesHeading(notes.size, report.ayahs > 0)
        items(notes) { NoteCard(practice, it, texts[it.word]) }
        similarPlaces(practice, report)
    }
}

/** What the engine noted, or that it noted nothing, or that it did not know the recitation at all. */
internal fun LazyListScope.notesHeading(
    notes: Int,
    recognized: Boolean,
    noted: Boolean = notes > 0,
) {
    item {
        if (noted) {
            Text(
                stringResource(Res.string.recite_notes, notes.toArabicIndicDigits()),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium.asHeading(),
            )
        } else {
            Text(stringResource(if (recognized) Res.string.recite_no_notes else Res.string.recite_empty))
        }
    }
}

/** Possible matches are deliberately reviewed apart from the notes: they are no mistakes. */
internal fun LazyListScope.similarPlaces(
    practice: Memorization,
    report: PracticeReport,
) {
    if (report.ambiguous.isEmpty()) return
    item {
        Text(
            stringResource(Res.string.recite_similar_review),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium.asHeading(),
        )
    }
    items(report.ambiguous.mapNotNull(AyahKey::parse)) {
        SimilarAyah(it)
        ConfirmSpot(practice, it.toString())
    }
}

/** The words of the notes; one whose text is not there shows by its place alone. */
@Composable
internal fun rememberWordTexts(notes: List<Warning>): Map<WordRef, String> {
    val study = koinInject<StudyRepository>()
    val words = notes.map { it.word }
    val texts by produceState(emptyMap(), words) {
        value = words.mapNotNull { word -> study.textOf(word)?.let { word to it } }.toMap()
    }
    return texts
}

/**
 * One note: the word, its place, what the engine noted, the sounds it compared and one line on how to make the right
 * one. Dismissed, it keeps its place with only the word and the way back, so a wrong tap costs nothing.
 *
 * @param toggle dismisses the note or brings it back; `null` for a saved result.
 */
@Composable
internal fun NoteCard(
    practice: Memorization,
    note: Warning,
    text: String?,
    dismissed: Boolean = false,
    toggle: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 4.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                text?.let {
                    Text(
                        it,
                        Modifier.alpha(if (dismissed) DISMISSED_ALPHA else 1f),
                        style = MaterialTheme.typography.titleLarge.asQuranWord(),
                    )
                }
                Text(
                    note.place(),
                    Modifier.weight(1f),
                    color = AyWaBayanThemeTokens.colors.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Left,
                )
            }
            if (dismissed) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(Res.string.note_dismissed),
                        Modifier.weight(1f),
                        color = AyWaBayanThemeTokens.colors.secondaryText,
                    )
                    TextButton(onClick = { toggle?.invoke() }, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(Res.string.note_restore))
                    }
                }
            } else {
                NoteBody(note)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    toggle?.let {
                        TextButton(onClick = it, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(Res.string.note_dismiss))
                        }
                    }
                    ConfirmSpot(practice, note.word.toString())
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.NoteBody(note: Warning) {
    Text(note.label(), style = MaterialTheme.typography.titleSmall)
    (note.slip?.text() ?: note.madd?.text())?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    tipFor(note.kind, note.slip, note.madd)?.let {
        Text(
            stringResource(it),
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

private fun ReportWarning.asWarning(): Warning? {
    val key = AyahKey.parse(ayah) ?: return null
    return if (word < 1) null else Warning(WordRef(key, word), kind, false, slip, length)
}

/** In the order of the mushaf, not of the engine's decisions. */
internal val WarningOrder = compareBy<Warning>({ it.word.ayah }, { it.word.word })

private const val DISMISSED_ALPHA = 0.5f

@Composable
private fun SimilarAyah(key: AyahKey) {
    val study = koinInject<StudyRepository>()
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
    TextButton(onClick = { practice.confirmSpot(key) }, enabled = !confirmed, shapes = ButtonDefaults.shapes()) {
        Text(stringResource(if (confirmed) Res.string.report_confirmed else Res.string.report_confirm))
    }
}
