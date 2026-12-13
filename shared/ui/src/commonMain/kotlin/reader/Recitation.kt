package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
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
)

/** Audio belongs to the native engine. Only page-local decisions survive until the reader closes the review. */
internal class Recitation(
    private val practice: Memorization,
) {
    enum class Phase { IDLE, CHOOSING, LOADING, LISTENING, FINISHING, REVIEW, FAILED }

    val passages by lazy {
        practice.words.groupBy { it.ayah.surah }.map { (surah, group) ->
            Passage(surah, group.first().ayah.ayah, group.last().ayah.ayah)
        }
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
    var warnings by mutableStateOf(emptyMap<String, Warning>())
        private set
    val flagged by derivedStateOf { warnings.values.mapTo(mutableSetOf()) { it.word } }

    private var reciter: Reciter? = null
    private var take = 0
    private var words = emptyList<WordRef>()
    private var indices = emptyMap<WordRef, Int>()
    private var lastSpan = IntRange.EMPTY

    fun choose() {
        practice.playing = false
        phase = Phase.CHOOSING
    }

    fun start(
        engine: Reciter,
        passage: Passage,
    ) {
        if (phase != Phase.CHOOSING) return
        words = practice.words.filter(passage::contains)
        if (words.isEmpty()) return
        indices = words.withIndex().associate { it.value to it.index }
        lastSpan = IntRange.EMPTY
        progress = 0f
        failure = null
        phase = Phase.LOADING
        reciter = engine
        val id = ++take
        engine.start(passage.surah, passage.from, passage.to) { event ->
            if (take == id && reciter != null) receive(event)
        }
    }

    fun stop() {
        if (phase != Phase.LISTENING) return
        phase = Phase.FINISHING
        reciter?.stop()
    }

    fun close() {
        take++
        reciter?.cancel()
        reciter = null
        current = null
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
                practice.setPageVisible(false, words)
                phase = Phase.LISTENING
            }

            is Heard -> {
                follow(event)
            }

            is Check -> {
                checkWord(event)
            }

            RecitationEvent.Ended -> {
                reciter = null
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
        val word = printedWord(event.surah, event.ayah, event.word) ?: return
        val index = indices[word] ?: return
        val start = printedWord(event.surah, event.startAyah, event.startWord)
        val first = if (start?.ayah == BAQARAH_OPENING) 0 else indices[start] ?: index
        current = word
        val span = first..index
        for (i in span) {
            if (i !in lastSpan) practice.reveal(words[i])
        }
        lastSpan = span
    }

    private fun checkWord(event: Check) {
        if (!event.confirmed) {
            warnings = warnings - event.id
            return
        }
        val word = printedWord(event.surah, event.ayah, event.word) ?: return
        if (word in indices) warnings = warnings + (event.id to Warning(word, event.errorClass))
    }
}

/**
 * Two differences between Tilawa ref-v3 and the printed word boxes: the latter count four introductory
 * basmala words at 2:1, and combine the first two words of 15:7 into a single box.
 */
private fun printedWord(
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
