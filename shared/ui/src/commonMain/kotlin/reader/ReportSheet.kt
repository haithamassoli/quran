package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItemDefaults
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
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.practice.SimilarSlip
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.settings.PracticeReport
import com.haithamassoli.aywabayan.ui.bookmarks.rememberTimeText
import com.haithamassoli.aywabayan.ui.designsystem.components.ButtonLabel
import com.haithamassoli.aywabayan.ui.designsystem.components.joinedShape
import com.haithamassoli.aywabayan.ui.designsystem.components.largeText
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.hifz.TakeGrades
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_refresh
import com.haithamassoli.aywabayan.ui.resources.recite_retry
import com.haithamassoli.aywabayan.ui.resources.recite_review
import com.haithamassoli.aywabayan.ui.resources.report_ayahs
import com.haithamassoli.aywabayan.ui.resources.report_duration
import com.haithamassoli.aywabayan.ui.resources.report_hints
import com.haithamassoli.aywabayan.ui.resources.report_notes
import com.haithamassoli.aywabayan.ui.resources.report_notes_title
import com.haithamassoli.aywabayan.ui.resources.report_repeat
import com.haithamassoli.aywabayan.ui.resources.report_review
import com.haithamassoli.aywabayan.ui.resources.report_time
import com.haithamassoli.aywabayan.ui.resources.study_back
import com.haithamassoli.aywabayan.ui.resources.tools_no_reports
import com.haithamassoli.aywabayan.ui.resources.tools_reports
import com.haithamassoli.aywabayan.ui.similar.rememberMemorized
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/**
 * The review of the take that has just ended, in one scroll: how it went, the reader's own voice, the notes, then what
 * the take says of the memorization, which follows the notes the reader lets stand. It is transient, and so is the
 * voice; only an explicit save adds an entry to the local history. What the reader does next stays at the foot, in reach
 * however many notes there are.
 */
@Composable
internal fun ReportSheet(
    state: Recitation,
    engine: Reciter,
) {
    val review = state.review ?: return
    // Kept here, over the question: the reader who goes back finds the review as they left it.
    val playback = review.recording?.let { rememberTakePlayback(it) }?.takeUnless { it.silent }
    val scroll = rememberLazyListState()
    val facts = rememberReviewFacts(review)
    var leaving by remember(review) { mutableStateOf(false) }
    if (leaving) {
        DeleteRecordingDialog(back = { leaving = false }, delete = state::close)
        return
    }
    val close = {
        if (playback == null || playback.saved == true) {
            state.close()
        } else {
            playback.pause()
            leaving = true
        }
    }
    PracticeSheet(Res.string.recite_review, close) {
        ReviewBody(state.practice, review, facts, playback, scroll, Modifier.weight(1f, fill = false))
        NextTake(
            repeat = { state.retry(engine) },
            another = {
                state.close()
                state.recite(engine)
            },
        )
    }
}

/**
 * What the review looks up besides the take itself.
 *
 * @param slips `null` until they are known.
 * @param comesBack «حفظي» will ask about them.
 */
private class ReviewFacts(
    val slips: List<SimilarSlip>?,
    val comesBack: Boolean,
    val texts: Map<WordRef, String>,
)

@Composable
private fun rememberReviewFacts(review: TakeReview): ReviewFacts {
    val slips = rememberSlips(review)
    val comesBack = rememberMemorized()?.let { slipPairs(slips.orEmpty(), it).isNotEmpty() } == true
    return ReviewFacts(slips, comesBack, rememberWordTexts(remember(review) { review.notes.map { it.warning.word } }))
}

@Composable
private fun ReviewBody(
    practice: Memorization,
    review: TakeReview,
    facts: ReviewFacts,
    playback: TakePlayback?,
    scroll: LazyListState,
    modifier: Modifier = Modifier,
) {
    val report = review.report
    val slips = facts.slips.orEmpty()
    LazyColumn(
        modifier,
        scroll,
        // The last card stands clear of the buttons at the foot.
        contentPadding = PaddingValues(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        item {
            val outcome = takeOutcome(report.notes, review.notes.isNotEmpty(), facts.slips?.size, report.ayahs > 0)
            val saved = practice.options.reports.holds(report)
            TakeHero(
                outcome,
                if (outcome == TakeOutcome.SLIPS) slips.size else report.notes,
                report,
                review.ayahs,
                save = { practice.saveResult(report) }.takeUnless { saved },
            )
        }
        playback?.let { item { TakePlayerCard(it, Modifier.padding(top = CardGap)) } }
        if (review.notes.isNotEmpty()) {
            item {
                ReviewHeading(
                    stringResource(Res.string.report_notes_title),
                    Modifier.padding(top = SectionGap, bottom = 6.dp),
                )
            }
        }
        itemsIndexed(review.notes, key = { _, note -> note.key }) { index, note ->
            NoteCard(
                practice,
                note.warning,
                facts.texts[note.warning.word],
                joinedShape(index, review.notes.size),
                note.key in review.dismissed,
            ) { review.toggle(note, practice) }
        }
        slipSection(slips, back = facts.comesBack) { practice.compare(it.from, card = it.card) }
        if (review.results.isNotEmpty()) item { TakeGrades(review, Modifier.padding(top = SectionGap)) }
    }
}

/** The same stretch again is what most readers want after a review; a take of anything else is beside it. */
@Composable
private fun NextTake(
    repeat: () -> Unit,
    another: () -> Unit,
) {
    val size = ButtonDefaults.MediumContainerHeight
    val again: @Composable (Modifier) -> Unit = {
        Button(repeat, ButtonDefaults.shapes(), it.heightIn(min = size), contentPadding = NextPadding) {
            ButtonLabel(Res.drawable.ic_refresh, stringResource(Res.string.report_repeat))
        }
    }
    val new: @Composable (Modifier) -> Unit = {
        FilledTonalButton(another, ButtonDefaults.shapes(), it.heightIn(min = size), contentPadding = NextPadding) {
            ButtonLabel(Res.drawable.ic_recite, stringResource(Res.string.recite_retry))
        }
    }
    if (largeText) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            again(Modifier.fillMaxWidth())
            new(Modifier.fillMaxWidth())
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            again(Modifier.weight(1f))
            new(Modifier.weight(1f))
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

/** Between two cards, and over the heading of a part. The list itself has only the thin gap of joined cards. */
private val CardGap = 8.dp
internal val SectionGap = 16.dp
private val NextPadding = PaddingValues(horizontal = 12.dp)
private const val MINUTE = 60
