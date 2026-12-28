package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.hifz.HifzHeard
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.heard
import com.haithamassoli.aywabayan.core.hifz.recitedThrough
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.mushaf.printedWord
import com.haithamassoli.aywabayan.core.mushaf.textWord
import com.haithamassoli.aywabayan.core.practice.isMemorizationNote
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.ui.designsystem.components.withoutQuranMarks
import com.haithamassoli.aywabayan.ui.reader.ADDED_WORD
import com.haithamassoli.aywabayan.ui.reader.Passage
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Failure
import com.haithamassoli.aywabayan.ui.reader.Reciter
import com.haithamassoli.aywabayan.ui.reader.Suspicions.Companion.WRONG_WORD
import com.haithamassoli.aywabayan.ui.reader.TakeMetrics
import com.haithamassoli.aywabayan.ui.reader.TakeRequest
import com.haithamassoli.aywabayan.ui.reader.Teacher
import com.haithamassoli.aywabayan.ui.reader.Warning
import com.haithamassoli.aywabayan.ui.reader.after
import com.haithamassoli.aywabayan.ui.reader.printedWord
import com.haithamassoli.aywabayan.ui.reader.settle
import com.haithamassoli.aywabayan.ui.reader.withNote
import com.haithamassoli.aywabayan.ui.reader.withdrawnWords

/** The words of an answer in one line, over all its [rows]: Tilawa and the page number them by ayah. */
internal class AnswerWords(
    private val rows: List<SearchableAyah>,
    /** How many of the first are on the screen with the question. */
    val given: Int,
) {
    private val texts = rows.map { it.text.withoutQuranMarks().split(' ') }
    private val flat = texts.flatten()
    private val starts = texts.runningFold(0) { sum, words -> sum + words.size }

    /** How many words each ayah has. */
    val sizes: List<Int> get() = texts.map { it.size }
    val passage: Passage get() = Passage(rows.first().key.surah, rows.first().key.ayah, rows.last().key.ayah)

    /** `null` for a word of another ayah, or of the basmala that the text of البقرة 1 leaves out. */
    fun placeOf(word: WordRef): Int? {
        val ayah = rows.indexOfFirst { it.key == word.ayah }.takeIf { it >= 0 } ?: return null
        return (word.textWord - 1).takeIf { it in texts[ayah].indices }?.plus(starts[ayah])
    }

    fun placesOf(notes: List<Warning>): Set<Int> = notes.mapNotNullTo(mutableSetOf()) { placeOf(it.word) }

    /** The places of the words [read] says yes to. */
    fun places(read: (WordRef) -> Boolean): Set<Int> =
        buildSet {
            rows.forEachIndexed { ayah, row ->
                for (word in texts[ayah].indices) if (read(row.key.printedWord(word + 1))) add(starts[ayah] + word)
            }
        }

    val count: Int get() = starts.last()

    fun text(place: Int): String = flat[place]

    /** The first [count] words. */
    fun first(count: Int): String = flat.take(count).joinToString(" ")

    /** The number of the ayah that ends with the word at [place]; `null` within one. */
    fun endOf(place: Int): Int? = rows.getOrNull(starts.indexOf(place + 1) - 1)?.key?.ayah

    /** The words the reader said last before [place], to go back to. */
    fun before(place: Int): String = flat.subList((place - LEAD_WORDS).coerceAtLeast(0), place).joinToString(" ")
}

/** What the takes of one test share: the model, loaded once, and whether the reader knows what listening does. */
@Stable
internal class TestVoice(
    introduced: Boolean,
    val vibration: Boolean,
    private val introduce: () -> Unit,
) {
    var introduced = introduced
        private set

    /** The engine is wanted from the first answer recited on. A test answered by hand never loads it. */
    var wanted by mutableStateOf(false)
    var engine by mutableStateOf<Reciter?>(null)

    fun accept() {
        introduced = true
        introduce()
    }
}

/**
 * The answer of one question, said to the microphone. While the reader recites, the words they have said come out from
 * under the bars ([read]) and nothing is noted, or the test would help them; the marks come with the answer. An exam
 * ([examined]) shows no word at all, and as an examiner would, it stops the reader at a mistake ([Teacher]), and gives
 * the word when asked.
 *
 * It keeps no recording. A take cut short by leaving the app or the question says nothing of the answer.
 *
 * TooManyFunctions is suppressed: the buttons of the question and the events of the engine move the same few states.
 */
@Suppress("TooManyFunctions")
@Stable
internal class AnswerTake(
    private val voice: TestVoice,
    private val question: HifzQuestion,
    private val words: AnswerWords,
    private val lines: Int,
    examined: Boolean,
    private val done: (HifzHeard) -> Unit,
) {
    enum class Phase { IDLE, INTRO, LOADING, LISTENING, FINISHING, FAILED }

    var phase by mutableStateOf(Phase.IDLE)
        private set
    val running get() = phase == Phase.LOADING || phase == Phase.LISTENING || phase == Phase.FINISHING
    var progress by mutableFloatStateOf(0f)
        private set
    var failure by mutableStateOf<Failure?>(null)
        private set

    /** Something of the answer has been heard. */
    var recognized by mutableStateOf(false)
        private set

    /** The places of the words heard so far. One the tracker takes back is covered again. */
    var read by mutableStateOf(emptySet<Int>())
        private set

    /** The place of the word heard last. */
    var at by mutableStateOf<Int?>(null)
        private set

    /**
     * The reader has come to the end of what was asked: once they are silent too, the take is over. Not while they go
     * back to a word that was told, after the voice was at the end before.
     */
    val through: Boolean
        get() =
            phase == Phase.LISTENING && stopped == null && (told == null || told?.let(words::placeOf) == at) &&
                question.recitedThrough(words.count, words.given + hints, read, lines)

    /** The take before this one ended without an answer in it. */
    var unheard by mutableStateOf(false)
        private set

    /** The place of the word an exam waits at. */
    val stopped: Int? get() = teacher?.stop?.word?.let(words::placeOf)

    /** The word the reader asked to be given, until the voice has gone past it. */
    var told by mutableStateOf<WordRef?>(null)
        private set

    private val examiner = examined
    private var teacher by mutableStateOf<Teacher?>(null)
    private val given = mutableSetOf<WordRef>()

    /** The words the reader had shown to them before the take, which they need not say. */
    private var hints = 0
    private var warnings = emptyMap<String, Warning>()
    private var metrics = TakeMetrics()
    private var engine: Reciter? = null
    private var take = 0

    /** «سمّع الجواب», and another attempt. */
    fun request(hints: Int = this.hints) {
        if (running) return
        this.hints = hints
        reset()
        voice.wanted = true
        phase = if (voice.introduced) Phase.LOADING else Phase.INTRO
    }

    fun accept() {
        if (phase != Phase.INTRO) return
        voice.accept()
        phase = Phase.LOADING
    }

    /** Once the engine is there. Again for the same request it does nothing. */
    fun start(engine: Reciter) {
        if (phase != Phase.LOADING || this.engine != null) return
        this.engine = engine
        val id = take
        engine.start(TakeRequest(words.passage)) { event -> if (take == id) receive(event) }
    }

    /** «انتهيت»: the last decisions still come. */
    fun finish() {
        if (phase != Phase.LISTENING) return
        teacher?.finish()
        phase = Phase.FINISHING
        engine?.stop()
    }

    fun cancel() {
        val running = engine
        reset()
        running?.cancel()
        phase = Phase.IDLE
    }

    /** «افتح عليّ». */
    fun tell() {
        if (phase != Phase.LISTENING) return
        val word = teacher?.stop?.word ?: return
        given += word
        told = word
        teacher?.skip()
    }

    private fun reset() {
        take++
        engine = null
        teacher = if (examiner) Teacher() else null
        metrics = TakeMetrics()
        warnings = emptyMap()
        given.clear()
        told = null
        progress = 0f
        failure = null
        recognized = false
        unheard = false
        read = emptySet()
        at = null
    }

    private fun receive(event: RecitationEvent) {
        when (event) {
            is RecitationEvent.Loading -> {
                progress = event.fraction.coerceIn(0f, 1f)
            }

            RecitationEvent.Listening -> {
                metrics.begin()
                phase = Phase.LISTENING
            }

            is RecitationEvent.Searching -> {
                if (!event.held) teacher?.lost()
            }

            is RecitationEvent.Heard -> {
                follow(event)
            }

            is RecitationEvent.Withdrawn -> {
                metrics.withdraw(event.words.flatMapTo(mutableSetOf(), ::withdrawnWords))
                read = words.places(metrics.evidence::read)
            }

            is RecitationEvent.Check -> {
                check(event)
            }

            RecitationEvent.StopRequested -> {
                if (phase == Phase.LOADING) cancel() else finish()
            }

            RecitationEvent.ScreenOnly -> {}

            // It asked for none.
            is RecitationEvent.Recorded -> {
                event.recording.delete()
            }

            RecitationEvent.Ended -> {
                end()
            }

            is Failure -> {
                engine = null
                failure = event
                phase = Phase.FAILED
            }
        }
    }

    private fun follow(event: RecitationEvent.Heard) {
        val word = asked(event.surah, event.ayah, event.word) ?: return
        val first = asked(event.startSurah, event.startAyah, event.startWord)?.takeUnless { it.after(word) } ?: word
        recognized = true
        metrics.observe(first, word)
        read = words.places(metrics.evidence::read)
        words.placeOf(word)?.let { at = it }
        obey(teacher?.heard(first, word) ?: Teacher.Turn.NONE)
        if (told?.let(word::after) == true) told = null
    }

    private fun check(event: RecitationEvent.Check) {
        val word = asked(event.surah, event.ayah, event.word)
        if (word != null) obey(teacher?.check(event, word) ?: Teacher.Turn.NONE)
        if (!event.confirmed && !event.provisional) {
            warnings = warnings.settle(event, word)
        } else if (word != null) {
            warnings = warnings.withNote(event.id, Warning(word, event.errorClass, event.provisional))
        }
    }

    private fun obey(turn: Teacher.Turn) {
        if (turn != Teacher.Turn.STOPPED) return
        val place = stopped
        when {
            // Words on the screen, or none of the text: nothing to stop for.
            place == null || place < words.given -> teacher?.skip()

            else -> engine?.alert(vibrate = voice.vibration)
        }
    }

    private fun end() {
        engine = null
        phase = Phase.IDLE
        // A word added beside the right one leaves that one as it is.
        val wrong =
            warnings.values
                .filter { !it.provisional && it.kind != ADDED_WORD && isMemorizationNote(it.kind) }
        val (changed, left) = (wrong + teacher?.missed?.values.orEmpty()).partition { it.kind == WRONG_WORD }
        val heard =
            question.heard(
                words.sizes,
                words.given,
                read,
                words.placesOf(left),
                lines,
                words.placesOf(changed),
                given.mapNotNullTo(mutableSetOf(), words::placeOf),
            )
        if (heard.grade == null) unheard = true else done(heard)
    }

    private fun asked(
        surah: Int,
        ayah: Int,
        word: Int,
    ): WordRef? = printedWord(surah, ayah, word)?.takeIf(words.passage::contains)
}

private const val LEAD_WORDS = 3
