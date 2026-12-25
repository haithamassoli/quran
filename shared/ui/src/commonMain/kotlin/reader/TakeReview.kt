package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzRecitation
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.after
import com.haithamassoli.aywabayan.core.hifz.memorized
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.core.hifz.slipPairs
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.practice.HeardStretch
import com.haithamassoli.aywabayan.core.practice.SimilarSlip
import com.haithamassoli.aywabayan.core.practice.isMemorizationNote
import com.haithamassoli.aywabayan.core.practice.similarSlips
import com.haithamassoli.aywabayan.core.search.SimilarTable
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.data.settings.PracticeReport
import com.haithamassoli.aywabayan.data.settings.ReportWarning
import com.haithamassoli.aywabayan.ui.designsystem.attempt
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.hifz.HeardPart
import com.haithamassoli.aywabayan.ui.hifz.apply
import com.haithamassoli.aywabayan.ui.hifz.heardOn
import com.haithamassoli.aywabayan.ui.hifz.localDay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** A note of a finished take. [key] stays the same while the reader dismisses it and brings it back. */
internal data class TakeNote(
    val key: String,
    val warning: Warning,
)

/**
 * What a finished take leaves to look over. The engine makes mistakes too, so the reader can say of a note that it is
 * none («ليس خطأً»): the notes themselves never change, and everything that counts them follows [dismissed] (the
 * figures, the page, a result already saved and the record of «حفظي»).
 */
internal class TakeReview(
    private val summary: PracticeReport,
    notes: Map<String, Warning>,
    private val evidence: TakeEvidence,
    val recording: TakeRecording?,
) {
    val notes =
        notes
            .map { (key, warning) ->
                TakeNote(key, warning)
            }.sortedWith(compareBy(WarningOrder) { it.warning })

    /** From where to where the reader recited, which can be less than the passage they chose. */
    val ayahs get() = evidence.ayahs

    var dismissed by mutableStateOf(emptySet<String>())
        private set

    private val standing by derivedStateOf { this.notes.filter { it.key !in dismissed }.map { it.warning } }

    val flagged by derivedStateOf { standing.mapTo(mutableSetOf()) { it.word } }

    /**
     * What the reader left out or changed, and what the teacher stopped them at. A note on a sound is not one, nor is a
     * word added beside this one, which was read as it is.
     */
    private val missed by derivedStateOf {
        this.notes
            .filter {
                val forgotten = isMemorizationNote(it.warning.kind) && it.warning.kind != ADDED_WORD
                it.key !in dismissed && (it.key.startsWith(TEACHER_MISSED) || forgotten)
            }.map { it.warning.word }
            .distinct()
    }

    /**
     * Where the reader went from one place to another like it. Asked for with the review, not with the take: the table
     * may still be on its way, and the order of the take, which tells a slip, is not kept in a saved result.
     */
    fun slips(table: SimilarTable): List<SimilarSlip> {
        val heard = evidence.path.map { HeardStretch(it.first, it.last) }
        return similarSlips(table, heard, evidence.withdrawn, missed)
    }

    val report by derivedStateOf { summary.copy(warnings = standing.map(Warning::saved)) }

    /** What the take covered of the mushaf, once [judge] has found it. */
    private var heard by mutableStateOf(emptyList<HeardPart>())
    private var grades by mutableStateOf(emptyMap<Int, HifzStrength>())
    private var added by mutableStateOf(emptySet<Int>())
    private var record: (List<HifzRecitation>, Int?) -> Unit = { _, _ -> }
    private var changed: () -> Unit = {}

    /** How each part went, as the record has it or would have it. */
    val results by derivedStateOf {
        val faulty = standing.filter { isMemorizationNote(it.kind) }.mapTo(mutableSetOf()) { it.word } + evidence.hints
        heard.map { TakeResult(it, it.recitation(summary.timestamp, faulty, grades[it.unit]), counts(it)) }
    }

    private fun counts(part: HeardPart) = part.known || part.unit in added

    /** The reader's own word on a part, which stands whatever is dismissed after it. */
    fun grade(
        part: HeardPart,
        grade: HifzStrength,
    ) {
        grades = grades + (part.unit to grade)
        send(seconds = null)
    }

    /** What the reader recited without its being in the record joins it only when they say so. */
    fun add(part: HeardPart) {
        added = added + part.unit
        send(seconds = null)
    }

    /** With the time of the take each time, so that a change of it replaces what was recorded first. */
    private fun send(seconds: Int?) {
        val counted = results.filter { it.counts }.map { it.recitation }
        if (counted.isNotEmpty()) record(counted, seconds)
        changed()
    }

    /** «ليس خطأً», and «تراجع». */
    fun toggle(
        note: TakeNote,
        practice: Memorization,
    ) {
        dismissed = if (note.key in dismissed) dismissed - note.key else dismissed + note.key
        practice.configure(
            practice.options.copy(
                reports = practice.options.reports.map { if (it.timestamp == summary.timestamp) report else it },
            ),
        )
        send(seconds = null)
    }

    /**
     * Finds what the take covered and hands it to [save], with how long it took when that is all the take was. [slipped]
     * is called then and after each change by the reader, as each can change what [slips] finds.
     */
    suspend fun judge(
        mushaf: MushafRepository,
        hifz: HifzRecord,
        slipped: () -> Unit = {},
        save: (List<HifzRecitation>, Int?) -> Unit,
    ) {
        // An ayah is filed under the page it starts on, and can run on to the next one.
        val pages =
            evidence.stretches
                .flatMap { mushaf.pageOf(it.first.ayah)..mushaf.pageOf(it.last.ayah) + 1 }
                .filter(Mushaf::isValidPage)
                .distinct()
        // A word noted as missed was reached all the same, and stays so when the reader says it was not missed.
        val noted = notes.filter { isMemorizationNote(it.warning.kind) }.mapTo(mutableSetOf()) { it.warning.word }
        record = save
        changed = slipped
        heard = pages.flatMap { page -> hifz.heardOn(mushaf.page(page)) { it in noted || evidence.read(it) } }
        val ayahs = results.filter { it.counts }.sumOf { it.part.to - it.part.from + 1 }
        send(summary.seconds.takeIf { ayahs >= summary.ayahs })
    }
}

/** Before the word, the key of a note that is only the teacher's: the engine has none of it. */
internal const val TEACHER_MISSED = "missed:"

/** A part of the mushaf the take covered, and whether it [counts] in the record. */
internal class TakeResult(
    val part: HeardPart,
    val recitation: HifzRecitation,
    val counts: Boolean,
)

/**
 * Records how a take went. In [scope], the reader's own and not the exercise's: a reader who closes the review or
 * leaves the memorization at once keeps the result.
 */
internal class TakeResults(
    private val mushaf: MushafRepository,
    private val hifz: HifzRepository,
    /** The table of similar passages, or `null` when it cannot be read: the take is recorded without its slips then. */
    private val similar: suspend () -> SimilarTable?,
    private val scope: CoroutineScope,
    private val logger: Logger,
) {
    fun save(take: Recitation) {
        val review = take.review ?: return
        scope.launch {
            logger.loadOrNull("what a take covered") {
                review.judge(mushaf, hifz.record.first().on(localDay()), { pair(review) }, ::record)
            }
        }
    }

    /** After what the take covered, which may be the first the reader memorized of the two. */
    private fun pair(review: TakeReview) {
        scope.launch {
            logger.attempt("save the similar passages mixed in a take") {
                val slips = similar()?.let(review::slips) ?: return@attempt
                val at = review.report.timestamp
                val today = localDay()
                // In the record as it is by then: what the take covered may still be on its way there.
                hifz.update { record ->
                    val mixed = slipPairs(slips, record.memorized)
                    // Most takes mix nothing: only one that said otherwise before has something to take back.
                    val says = mixed.isNotEmpty() || record.pairs.any { it.at == at }
                    if (says) record.after(HifzCommand.Pairs(at, mixed), today) else record
                }
            }
        }
    }

    private fun record(
        recitations: List<HifzRecitation>,
        seconds: Int?,
    ) {
        scope.launch {
            logger.attempt("save a take") { hifz.apply(HifzCommand.Recite(recitations, seconds)) }
        }
    }
}

private fun Warning.saved() =
    ReportWarning(word.ayah.toString(), word.word, kind, slip?.expected, slip?.heard, madd?.rule?.id, madd?.held)

/** Tilawa's name for a word the mushaf does not have there. */
private const val ADDED_WORD = "added_word"
