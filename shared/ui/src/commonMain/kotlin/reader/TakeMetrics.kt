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

    /**
     * Where the voice went, in order, also outside the passage of the take: a reader who mixes two places goes on in the
     * other. Each as the tracker named it, since going back over words read before tells a slip from a search.
     */
    private val path = mutableListOf<ClosedWords>()

    /** Words Tilawa took back once it knew the place better, until they are heard again. */
    private val withdrawn = mutableSetOf<WordRef>()

    /** What the take can say of the pages it went over, once it is over. */
    val evidence
        get() =
            TakeEvidence(
                stretches.toList(),
                hints.toSet(),
                withdrawn.toSet(),
                path.toList(),
                heard.minOrNull()?.let { it..heard.max() },
            )

    fun begin() {
        heard.clear()
        stretches.clear()
        path.clear()
        withdrawn.clear()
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
        val span = ClosedWords(first, last)
        withdrawn.removeAll { it in span }
        val latest = stretches.lastOrNull()
        if (latest != null && (first in latest || latest.first in span)) {
            // A reader who goes back some words has still read those further on.
            stretches[stretches.lastIndex] =
                ClosedWords(
                    if (latest.first.after(first)) first else latest.first,
                    if (last.after(latest.last)) last else latest.last,
                )
        } else {
            stretches.add(span)
        }
    }

    /** The voice was at [first] to [last], in the passage of the take or not. */
    fun follow(
        first: WordRef,
        last: WordRef,
    ) {
        val span = ClosedWords(first, last)
        withdrawn.removeAll { it in span }
        val latest = path.lastOrNull()
        // The tracker sends a stretch again as it grows.
        if (latest?.first == first && !latest.last.after(last)) path[path.lastIndex] = span else path.add(span)
    }

    /** [words] were read as another place: an ayah nothing else was read of counts no more. */
    fun withdraw(words: Collection<WordRef>) {
        withdrawn.addAll(words)
        // At once, for its words may be read again later, rightly.
        path.removeAll { it.first in withdrawn && it.last in withdrawn }
        for ((ayah, taken) in words.groupBy { it.ayah }) {
            val end = taken.maxOf { it.word }
            if (stretches.none { it.reads(ayah, end) }) heard.remove(ayah)
        }
    }

    /**
     * Whether a word of [ayah] still stands in this stretch. One that runs on past the ayah does not know its length:
     * then [end], the last word taken back, is its end, since Tilawa names every word it showed there.
     */
    private fun ClosedWords.reads(
        ayah: AyahKey,
        end: Int,
    ): Boolean {
        if (ayah < first.ayah || ayah > last.ayah) return false
        val from = if (ayah == first.ayah) first.word else 1
        val to = if (ayah == last.ayah) last.word else end
        return (from..to).any { WordRef(ayah, it) !in withdrawn }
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

    fun range(): Passage? {
        val first = heard.minOrNull() ?: return null
        val last = heard.max()
        return if (first.surah == last.surah) Passage(first.surah, first.ayah, last.ayah) else null
    }

    /** Without its notes: the reader can still dismiss some ([TakeReview]). */
    fun summary(): PracticeReport {
        stop()
        return PracticeReport(
            Clock.System.now().toEpochMilliseconds(),
            heard.minOrNull()?.toString(),
            elapsed,
            heard.size,
            hints.size,
            warnings = emptyList(),
            ambiguous = emptyList(),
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

/**
 * The words read in a take, those the reader uncovered by hand, and the [path] of the voice, as the tracker named it and
 * also outside the passage of the take.
 */
internal class TakeEvidence(
    val stretches: List<ClosedWords>,
    val hints: Set<WordRef>,
    val withdrawn: Set<WordRef>,
    val path: List<ClosedWords>,
    /** The first and the last ayah of them, or `null` when nothing was recognized. */
    val ayahs: ClosedRange<AyahKey>?,
) {
    fun read(word: WordRef) = word !in withdrawn && stretches.any { word in it }
}

/** A report is known by its time: its notes can change after it was saved. */
internal fun List<PracticeReport>.holds(report: PracticeReport) = any { it.timestamp == report.timestamp }

internal fun Memorization.saveResult(report: PracticeReport) {
    if (!options.reports.holds(report)) {
        configure(options.copy(reports = (listOf(report) + options.reports).take(REPORT_LIMIT)))
    }
}

private const val REPORT_LIMIT = 50
