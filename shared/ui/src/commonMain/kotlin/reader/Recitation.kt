package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.settings.PracticeReport
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Check
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Failure
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Heard

/** Tilawa accepts one contiguous range within one surah, even on pages that contain several surahs. */
internal data class Passage(
    val surah: Int,
    val from: Int,
    val to: Int,
) {
    fun contains(word: WordRef) = word.ayah.surah == surah && word.ayah.ayah in from..to
}

internal data class Warning(
    val word: WordRef,
    val kind: String,
    val provisional: Boolean,
)

/** Audio belongs to the native engine. One take can outlive many page exercises and their load placeholders. */
internal class Recitation(
    practice: Memorization,
) {
    var practice by mutableStateOf(practice)
        private set
    var metrics = TakeMetrics()
        private set
    var report by mutableStateOf<PracticeReport?>(null)
        private set
    private var followRange by mutableStateOf(false)
    val repeatRange get() = selected ?: metrics.range()

    enum class Phase { IDLE, INTRO, CHOOSING, LOADING, LISTENING, FINISHING, REVIEW, FAILED }

    val passages get() =
        practice.words.groupBy { it.ayah.surah }.map { (surah, group) ->
            Passage(surah, group.first().ayah.ayah, group.last().ayah.ayah)
        }

    var phase by mutableStateOf(Phase.IDLE)
        private set
    val active get() = phase == Phase.LOADING || phase == Phase.LISTENING || phase == Phase.FINISHING
    var progress by mutableFloatStateOf(0f)
        private set
    var failure by mutableStateOf<Failure?>(null)
        private set
    var current by mutableStateOf<WordRef?>(null)
        private set
    var recognized by mutableStateOf(false)
        private set
    var candidates by mutableStateOf(emptyList<AyahKey>())
        private set
    var similar by mutableStateOf(emptyList<AyahKey>())
        private set
    var warnings by mutableStateOf(emptyMap<String, Warning>())
        private set
    val flagged by derivedStateOf { warnings.values.mapTo(mutableSetOf()) { it.word } }

    val provisional by derivedStateOf {
        val grouped = warnings.values.groupBy { it.word }
        grouped.filterValues { notes -> notes.all { it.provisional } }.keys
    }
    var latest by mutableStateOf<String?>(null)
        private set

    /** The live note whose seconds are over. Kept here, since turning the phone rebuilds what shows the note. */
    var expiredNote by mutableStateOf<Pair<String, Warning>?>(null)

    private var reciter: Reciter? = null
    private var take = 0
    private var selected by mutableStateOf<Passage?>(null)
    private val spans = mutableListOf<HeardSpan>()
    val destination by derivedStateOf {
        val range = selected
        when {
            range == null -> current?.ayah
            !followRange -> null
            recognized -> current?.ayah
            else -> current?.ayah ?: AyahKey(range.surah, range.from)
        }
    }

    /** Audio continues while the destination is loading. Replay just the evidence on the newly printed page. */
    fun attach(page: Memorization) {
        practice = page
        for (span in spans) span.reveal(page)
    }

    /** Opens the intro or the passage picker. Never over a running take: closing the picker would throw it away. */
    fun choose(step: Phase = Phase.CHOOSING) {
        if (active) return
        phase = step
    }

    fun start(
        engine: Reciter,
        passage: Passage?,
        follow: Boolean = false,
    ) {
        if (phase != Phase.CHOOSING && phase != Phase.INTRO) return
        if (!follow && passage != null && practice.words.none(passage::contains)) return
        if (!practice.options.recitationIntroduced) {
            practice.configure(practice.options.copy(recitationIntroduced = true))
        }
        followRange = follow
        selected = passage
        progress = 0f
        failure = null
        phase = Phase.LOADING
        reciter = engine
        val id = ++take
        engine.start(passage, practice.options.pronunciation) { event ->
            if (take == id && reciter != null) receive(event)
        }
    }

    fun retry(engine: Reciter) {
        val range = repeatRange
        metrics.retried(practice)
        close()
        choose()
        start(engine, range, follow = true)
    }

    fun stop() {
        if (phase != Phase.LISTENING) return
        metrics.stop()
        phase = Phase.FINISHING
        reciter?.stop()
    }

    fun close() {
        take++
        reciter?.cancel()
        reciter = null
        current = null
        latest = null
        expiredNote = null
        selected = null
        metrics = TakeMetrics()
        report = null
        spans.clear()
        recognized = false
        candidates = emptyList()
        similar = emptyList()
        warnings = emptyMap()
        phase = Phase.IDLE
    }

    fun interrupt() {
        if (reciter != null) close()
    }

    private fun receive(event: RecitationEvent) {
        when (event) {
            is RecitationEvent.Loading -> {
                progress = event.fraction.coerceIn(0f, 1f)
            }

            RecitationEvent.Listening -> {
                // Keep manual progress intact if permission or loading failed.
                practice.setPageVisible(false, selected?.let { practice.words.filter(it::contains) } ?: practice.words)
                metrics.begin()
                phase = Phase.LISTENING
            }

            is RecitationEvent.Searching -> {
                current = null
                candidates = event.candidates.takeIf { it.size > 1 }.orEmpty()
                if (candidates.isNotEmpty()) similar = (similar + candidates).distinct()
                val here = event.places.takeIf { selected == null }?.onlyWordIn(practice.words)
                if (here != null) {
                    current = here
                    candidates = emptyList()
                    practice.reveal(here)
                }
            }

            is Heard -> {
                follow(event)
            }

            is Check -> {
                checkWord(event)
            }

            RecitationEvent.Ended -> {
                reciter = null
                warnings = warnings.filterValues { !it.provisional }
                report = metrics.summary(warnings.values, similar)
                phase = Phase.REVIEW
            }

            is Failure -> {
                reciter = null
                failure = event
                phase = Phase.FAILED
            }
        }
    }

    /** Only the observed span is evidence. A new lock after a skip must leave the gap hidden. */
    private fun follow(event: Heard) {
        val word = printedWord(event.surah, event.ayah, event.word)?.takeIf(::accepts) ?: return
        val start = printedWord(event.startSurah, event.startAyah, event.startWord)
        val first =
            when {
                start == null || !accepts(start) || start.after(word) -> word
                start.ayah == BAQARAH_OPENING -> WordRef(start.ayah, 1)
                else -> start
            }
        candidates = emptyList()
        recognized = true
        current = word
        metrics.observe(first.ayah, word.ayah)
        val span = HeardSpan(first, word)
        val previous = spans.lastOrNull()
        if (previous == span) return
        if (previous != null && span.covers(previous)) spans.removeAt(spans.lastIndex)
        spans.add(span)
        span.reveal(practice, previous)
    }

    private fun accepts(word: WordRef): Boolean =
        selected == null || (selected?.contains(word) == true && (followRange || word in practice.words))

    private fun checkWord(event: Check) {
        if (!event.confirmed && !event.provisional) {
            warnings = warnings - event.id
            return
        }
        val word = printedWord(event.surah, event.ayah, event.word) ?: return
        if (accepts(word)) {
            warnings = warnings + (event.id to Warning(word, event.errorClass, event.provisional))
            latest = event.id
        }
    }
}

/** Follow the voice from anywhere at once. Only the first take stops to explain the download and privacy. */
internal fun Recitation.recite(engine: Reciter) {
    if (active) return
    choose(Recitation.Phase.INTRO)
    if (practice.options.recitationIntroduced) start(engine, null)
}

/**
 * Tilawa takes no hint about the page on screen. When a free take fits several places and just one of them is on
 * this page, show the word there meanwhile. It is no evidence: the review and page turns wait for a lock.
 */
private fun List<RecitationLocation>.onlyWordIn(page: List<WordRef>): WordRef? =
    mapNotNull { printedWord(it.surah, it.ayah, it.word) }
        .filter { it in page }
        .distinctBy { it.ayah }
        .singleOrNull()

private fun WordRef.after(other: WordRef) = ayah > other.ayah || (ayah == other.ayah && word > other.word)

/** Coordinates stay in mushaf order even when the first word is on the previous page. */
private data class HeardSpan(
    val first: WordRef,
    val last: WordRef,
) {
    private operator fun contains(word: WordRef): Boolean =
        word.ayah in first.ayah..last.ayah &&
            (word.ayah != first.ayah || word.word >= first.word) &&
            (word.ayah != last.ayah || word.word <= last.word)

    fun covers(other: HeardSpan) = other.first in this && other.last in this

    fun reveal(
        page: Memorization,
        previous: HeardSpan? = null,
    ) {
        val words = page.words
        if (words.isEmpty() || first.after(words.last()) || words.first().after(last)) return
        for (word in words) {
            if (word in this && (previous == null || word !in previous)) page.reveal(word)
        }
    }
}

/**
 * Two differences between Tilawa ref-v3 and the printed word boxes: the latter count four introductory
 * basmala words at 2:1, and combine the first two words of 15:7 into a single box. The memorization and the
 * reader's [VoiceFollow] both map Tilawa's words through it.
 */
internal fun printedWord(
    surah: Int,
    ayah: Int,
    word: Int,
): WordRef? {
    val key = AyahKey.of(surah, ayah)
    if (key == null || word < 1) return null
    val number =
        when (key) {
            BAQARAH_OPENING -> word + BASMALA_WORDS
            HIJR_JOIN -> maxOf(1, word - 1)
            else -> word
        }
    return WordRef(key, number)
}

private val BAQARAH_OPENING = AyahKey(2, 1)
private val HIJR_JOIN = AyahKey(15, 7)
private const val BASMALA_WORDS = 4
