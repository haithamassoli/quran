package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.slipPairs
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.settings.PracticeReport
import com.haithamassoli.aywabayan.ui.bookmarks.rememberTimeText
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.hifz.TakeGrades
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.recite_retry
import com.haithamassoli.aywabayan.ui.resources.recite_review
import com.haithamassoli.aywabayan.ui.resources.report_ayahs
import com.haithamassoli.aywabayan.ui.resources.report_duration
import com.haithamassoli.aywabayan.ui.resources.report_hints
import com.haithamassoli.aywabayan.ui.resources.report_notes
import com.haithamassoli.aywabayan.ui.resources.report_repeat
import com.haithamassoli.aywabayan.ui.resources.report_review
import com.haithamassoli.aywabayan.ui.resources.report_save
import com.haithamassoli.aywabayan.ui.resources.report_saved
import com.haithamassoli.aywabayan.ui.resources.report_time
import com.haithamassoli.aywabayan.ui.resources.study_back
import com.haithamassoli.aywabayan.ui.resources.tools_no_reports
import com.haithamassoli.aywabayan.ui.resources.tools_reports
import com.haithamassoli.aywabayan.ui.similar.rememberMemorized
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/**
 * The review of the take that has just ended, in one scroll: the reader's own voice, the figures, then the notes. It is
 * transient, and so is the voice; only an explicit save adds an entry to the local history. What the reader does next
 * stays at the foot, in reach however many notes there are.
 */
@Composable
internal fun ReportSheet(
    state: Recitation,
    engine: Reciter,
) {
    val review = state.review ?: return
    val practice = state.practice
    val report = review.report
    val slips = rememberSlips(review)
    val comesBack = rememberMemorized()?.let { slipPairs(slips, it).isNotEmpty() } == true
    val texts = rememberWordTexts(remember(review) { review.notes.map { it.warning } })
    PracticeSheet(Res.string.recite_review, state::close) {
        val playback = review.recording?.let { rememberTakePlayback(it) }?.takeIf { it.length > 0 }
        LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            playback?.let { item { TakePlayerCard(it) } }
            item { Summary(report) }
            if (review.results.isNotEmpty()) item { TakeGrades(review) }
            // By what the engine noted: dismissing the last note must not say that there was none.
            // Nor does a review that names a slip say that all went well.
            if (review.notes.isNotEmpty() || slips.isEmpty()) {
                notesHeading(report.notes, state.recognized, noted = review.notes.isNotEmpty())
            }
            items(review.notes, key = { it.key }) { note ->
                NoteCard(practice, note.warning, texts[note.warning.word], note.key in review.dismissed) {
                    review.toggle(note, practice)
                }
            }
            slipSection(slips, back = comesBack) { practice.compare(it.from, card = it.card) }
        }
        val saved = practice.options.reports.holds(report)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { state.retry(engine) }) { Text(stringResource(Res.string.report_repeat)) }
            TextButton(enabled = !saved, onClick = { practice.saveResult(report) }) {
                Text(stringResource(if (saved) Res.string.report_saved else Res.string.report_save))
            }
            TextButton(onClick = {
                state.close()
                state.recite(engine)
            }) { Text(stringResource(Res.string.recite_retry)) }
        }
    }
}

@Composable
internal fun SavedReports(
    practice: Memorization,
    close: () -> Unit,
) {
    val reports = practice.options.reports
    var details by remember { mutableStateOf<PracticeReport?>(null) }
    PracticeSheet(Res.string.tools_reports, close) {
        val selected = details
        if (selected != null) {
            TextButton(onClick = { details = null }) { Text(stringResource(Res.string.study_back)) }
            Box(Modifier.fadesIn()) { SavedReview(practice, selected) }
            return@PracticeSheet
        }
        if (reports.isEmpty()) Text(stringResource(Res.string.tools_no_reports))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(reports) { report ->
                Text(
                    rememberTimeText(Instant.fromEpochMilliseconds(report.timestamp)),
                    style = MaterialTheme.typography.labelLarge,
                )
                Summary(report)
                if (report.notes > 0) {
                    TextButton(onClick = { details = report }) { Text(stringResource(Res.string.report_review)) }
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun Summary(report: PracticeReport) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        report.first?.let(AyahKey::parse)?.let {
            Text(recitationPlace(it), style = MaterialTheme.typography.titleMedium)
        }
        val minutes = report.seconds / MINUTE
        val seconds = report.seconds % MINUTE
        Metric(
            Res.string.report_time,
            stringResource(Res.string.report_duration, minutes.toArabicIndicDigits(), seconds.toArabicIndicDigits()),
        )
        Metric(Res.string.report_ayahs, report.ayahs.toArabicIndicDigits())
        Metric(Res.string.report_hints, report.hints.toArabicIndicDigits())
        Metric(Res.string.report_notes, report.notes.toArabicIndicDigits())
    }
}

@Composable
private fun Metric(
    label: StringResource,
    number: String,
) {
    Row(Modifier.fillMaxWidth()) {
        Text(stringResource(label), Modifier.weight(1f))
        Text(number, style = MaterialTheme.typography.titleMedium)
    }
}

private const val MINUTE = 60
