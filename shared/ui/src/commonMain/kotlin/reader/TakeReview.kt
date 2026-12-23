package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.practice.coversPage
import com.haithamassoli.aywabayan.core.practice.isMemorizationNote
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.data.settings.PageResult
import com.haithamassoli.aywabayan.data.settings.PracticeReport
import com.haithamassoli.aywabayan.data.settings.ReportWarning
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** A note of a finished take. [key] stays the same while the reader dismisses it and brings it back. */
internal data class TakeNote(
    val key: String,
    val warning: Warning,
)

/**
 * What a finished take leaves to look over. The engine makes mistakes too, so the reader can say of a note that it is
 * none («ليس خطأً»): the notes themselves never change, and everything that counts them follows [dismissed] (the
 * figures, the page, a result already saved and the map of the pages).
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

    var dismissed by mutableStateOf(emptySet<String>())
        private set

    private val standing by derivedStateOf { this.notes.filter { it.key !in dismissed }.map { it.warning } }

    val flagged by derivedStateOf { standing.mapTo(mutableSetOf()) { it.word } }

    val report by derivedStateOf { summary.copy(warnings = standing.map(Warning::saved)) }

    /** The pages this take covered, with the words of each and how many of them needed a hint. */
    private var covered = emptyMap<Int, Pair<Set<WordRef>, Int>>()

    /** «ليس خطأً», and «تراجع». */
    fun toggle(
        note: TakeNote,
        practice: Memorization,
    ) {
        dismissed = if (note.key in dismissed) dismissed - note.key else dismissed + note.key
        practice.configure(
            practice.options.copy(
                reports = practice.options.reports.map { if (it.timestamp == summary.timestamp) report else it },
                // A page recited again since has a result of its own.
                pages =
                    practice.options.pages +
                        results().filterKeys { practice.options.pages[it]?.at == summary.timestamp },
            ),
        )
    }

    /** Finds which pages the take covered and saves how they went («خريطة الحفظ»). */
    suspend fun judge(
        mushaf: MushafRepository,
        practice: () -> Memorization,
    ) {
        // An ayah is filed under the page it starts on, and can run on to the next one.
        val pages =
            evidence.stretches
                .flatMap { mushaf.pageOf(it.first.ayah)..mushaf.pageOf(it.last.ayah) + 1 }
                .filter(Mushaf::isValidPage)
                .distinct()
        // A word noted as missed was reached all the same, and stays so when the reader says it was not missed.
        val noted = notes.filter { isMemorizationNote(it.warning.kind) }.mapTo(mutableSetOf()) { it.warning.word }
        covered =
            pages
                .associateWith { page ->
                    mushaf.page(page).lines.flatMap { line ->
                        line.words.map { it.word }
                    }
                }.mapNotNull { (page, words) ->
                    val reached = words.map { word -> word in noted || evidence.read(word) }
                    if (!coversPage(reached)) return@mapNotNull null
                    page to (words.toSet() to words.count { it in evidence.hints })
                }.toMap()
        if (covered.isEmpty()) return
        with(practice()) {
            // The pages can be read after the reader has closed the review and recited one of them again.
            val fresh = results().filterKeys { (options.pages[it]?.at ?: 0) <= summary.timestamp }
            configure(options.copy(pages = options.pages + fresh))
        }
    }

    private fun results(): Map<Int, PageResult> {
        val missed = standing.filter { isMemorizationNote(it.kind) }.mapTo(mutableSetOf()) { it.word }
        return covered.mapValues { (_, page) ->
            val (words, hints) = page
            PageResult(summary.timestamp, words.size, words.count { it in missed }, hints)
        }
    }
}

/**
 * Saves how the pages of a take went. In [scope], the reader's own and not the exercise's: a reader who closes the
 * review or leaves the memorization at once keeps the result.
 */
internal class TakeResults(
    private val mushaf: MushafRepository,
    private val scope: CoroutineScope,
    private val logger: Logger,
    private val options: () -> MemorizationPreferences,
) {
    fun save(take: Recitation) {
        val review = take.review ?: return
        scope.launch {
            logger.loadOrNull("the pages of a take") {
                review.judge(mushaf) {
                    // An exercise the reader has left misses a change in the settings: writing it back would undo it.
                    take.practice.also { if (it.options != options()) it.adopt(options()) }
                }
            }
        }
    }
}

private fun Warning.saved() = ReportWarning(word.ayah.toString(), word.word, kind, slip?.expected, slip?.heard)
