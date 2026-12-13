package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.settings.PracticeReport
import com.haithamassoli.aywabayan.data.settings.ReportWarning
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

    fun begin() {
        heard.clear()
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

    fun summary(
        notes: Collection<Warning>,
        similar: List<AyahKey>,
    ): PracticeReport {
        stop()
        return PracticeReport(
            Clock.System.now().toEpochMilliseconds(),
            heard.minOrNull()?.toString(),
            elapsed,
            heard.size,
            hints.size,
            notes.map { ReportWarning(it.word.ayah.toString(), it.word.word, it.kind) },
            similar.map { it.toString() },
        )
    }
}

internal fun Memorization.saveResult(report: PracticeReport) {
    if (report !in options.reports) {
        configure(options.copy(reports = (listOf(report) + options.reports).take(REPORT_LIMIT)))
    }
}

private const val REPORT_LIMIT = 50
