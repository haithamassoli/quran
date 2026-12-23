package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.settings.PracticeReport
import kotlin.time.Clock
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** Exclude model loading, permission prompts and the final drain from practice time. */
internal class TakeMetrics(
    private val clock: TimeSource = TimeSource.Monotonic,
) {
    private var started: TimeMark? = null
    private var elapsed = 0
    private val hints = mutableSetOf<WordRef>()
    private val heard = linkedSetOf<AyahKey>()

    /** The stretches read, each as long as the tracker's windows overlapped: whole pages in a few entries. */
    private val stretches = mutableListOf<ClosedWords>()

    /** What the take can say of the pages it went over, once it is over. */
    val evidence get() = TakeEvidence(stretches.toList(), hints.toSet())

    fun begin() {
        heard.clear()
        stretches.clear()
        hints.clear()
        elapsed = 0
        started = clock.markNow()
    }

    fun hint(word: WordRef) {
        if (started != null) hints.add(word)
    }

    fun stop() {
        started?.let { elapsed = it.elapsedNow().inWholeSeconds.toInt() }
        started = null
    }

    /** The words [first] to [last] were read. */
    fun observe(
        first: WordRef,
        last: WordRef,
    ) {
        observe(first.ayah, last.ayah)
        val latest = stretches.lastOrNull()
        val span = ClosedWords(first, last)
        if (latest != null && first in latest) {
            stretches[stretches.lastIndex] = if (last.after(latest.last)) latest.copy(last = last) else latest
        } else if (latest != null && latest.first in span) {
            stretches[stretches.lastIndex] = span
        } else {
            stretches.add(span)
        }
    }

    /** A recognition window can contain multiple ayahs. Repeated windows count only once. */
    fun observe(
        first: AyahKey,
        last: AyahKey,
    ) {
        if (first > last) return
        var key = last
        heard.add(last)
        while (key != first) {
            key =
                if (key.ayah > 1) {
                    AyahKey(key.surah, key.ayah - 1)
                } else {
                    val previous = AyahKey(key.surah - 1, 1)
                    previous.copy(ayah = previous.surahInfo.ayahCount)
                }
            heard.add(key)
        }
    }

    fun retried(practice: Memorization) {
        practice.retryAyahs(heard)
    }

    fun range(): Passage? {
        val first = heard.minOrNull() ?: return null
        val last = heard.max()
        return if (first.surah == last.surah) Passage(first.surah, first.ayah, last.ayah) else null
    }

    /** Without its notes: the reader can still dismiss some ([TakeReview]). */
    fun summary(similar: List<AyahKey>): PracticeReport {
        stop()
        return PracticeReport(
            Clock.System.now().toEpochMilliseconds(),
            heard.minOrNull()?.toString(),
            elapsed,
            heard.size,
            hints.size,
            emptyList(),
            similar.map { it.toString() },
        )
    }
}

/** The words [first] to [last] of the mushaf, both included. */
internal data class ClosedWords(
    val first: WordRef,
    val last: WordRef,
) {
    operator fun contains(word: WordRef) = !first.after(word) && !word.after(last)
}

/** The words read in a take, and those the reader uncovered by hand. */
internal class TakeEvidence(
    val stretches: List<ClosedWords>,
    val hints: Set<WordRef>,
)

/** A report is known by its time: its notes can change after it was saved. */
internal fun List<PracticeReport>.holds(report: PracticeReport) = any { it.timestamp == report.timestamp }

internal fun Memorization.saveResult(report: PracticeReport) {
    if (!options.reports.holds(report)) {
        configure(options.copy(reports = (listOf(report) + options.reports).take(REPORT_LIMIT)))
    }
}

private const val REPORT_LIMIT = 50
