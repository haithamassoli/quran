package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.practice.Madd
import com.haithamassoli.aywabayan.core.practice.Slip
import com.haithamassoli.aywabayan.core.practice.isMemorizationNote
import com.haithamassoli.aywabayan.data.settings.PracticeReport
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Check
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Failure
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Heard
import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Tilawa accepts one contiguous range within one surah, even on pages that contain several surahs. */
internal data class Passage(
    val surah: Int,
    val from: Int,
    val to: Int,
) {
    fun contains(word: WordRef) = word.ayah.surah == surah && word.ayah.ayah in from..to
}

private class Scope(
    val passage: Passage?,
    val page: List<WordRef>?,
) {
    operator fun contains(word: WordRef) = passage == null || (passage.contains(word) && (page == null || word in page))
}

internal data class Warning(
    val word: WordRef,
    val kind: String,
    val provisional: Boolean,
    val slip: Slip? = null,
    val madd: Madd? = null,
)

/** Audio belongs to the native engine. One take can outlive many page exercises and their load placeholders. */
internal class Recitation(
    practice: Memorization,
) {
    var practice by mutableStateOf(practice)
        private set
    var metrics = TakeMetrics()
        private set
    var review by mutableStateOf<TakeReview?>(null)
        private set
    val report: PracticeReport? get() = review?.report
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
    private var teacher by mutableStateOf<Teacher?>(null)

    /** «وضع المعلّم»: the word the take waits at until the reader has gone back to it; null while it goes on. */
    val stopped get() = teacher?.stop
    val flagged by derivedStateOf {
        review?.flagged ?: (warnings.values.mapTo(mutableSetOf()) { it.word } + teacher?.missed?.keys.orEmpty())
    }

    val provisional by derivedStateOf {
        val grouped = warnings.values.groupBy { it.word }
        grouped.filterValues { notes -> notes.all { it.provisional } }.keys - teacher?.missed?.keys.orEmpty()
    }
    var latest by mutableStateOf<String?>(null)
        private set

    /** The live note whose seconds are over. Kept here, since turning the phone rebuilds what shows the note. */
    var expiredNote by mutableStateOf<Pair<String, Warning>?>(null)

    private var reciter: Reciter? = null
    private var take = 0
    private var selected by mutableStateOf<Passage?>(null)
    private val evidence = HeardWords()

    /** Without «وضع المعلّم», which weighs its own: what was left out is a note soon after, not ayahs later. */
    private var suspicions = Suspicions()

    private val doubts = Doubts()

    private var felt = FeltMistakes(teacher = false)

    /** What the take listens for: everything, or its passage, on this page only unless the take turns pages. */
    private val scope get() = Scope(selected, practice.words.takeUnless { followRange })

    /** Keeps the microphone while the app is off the screen («متابعة الاستماع والشاشة مقفلة»), as the take began. */
    var background = false
        private set

    /** The voice of the take that has just ended, until its review takes it. */
    private var recording: TakeRecording? = null

    /** The passage a take waits for while the reader reads what it does ([Phase.INTRO]), and whether it turns pages. */
    var proposal: Pair<Passage?, Boolean> = null to false

    /** The last words of the voice, also past the one the take waits at, and how many there were. */
    private var heard: Pair<WordRef, WordRef>? = null

    /** The tracker knows the place now, not only the last one it knew. */
    private var located = false
    var heardWords = 0
        private set
    val destination by derivedStateOf {
        val range = selected
        val current = current ?: stopped?.word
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
        evidence.attach(page)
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
        if (!practice.options.recordingIntroduced) {
            practice.configure(practice.options.copy(recitationIntroduced = true, recordingIntroduced = true))
        }
        review?.recording?.delete()
        review = null
        followRange = follow
        selected = passage
        progress = 0f
        failure = null
        phase = Phase.LOADING
        reciter = engine
        teacher = if (practice.options.teacher) Teacher() else null
        suspicions = Suspicions()
        felt = FeltMistakes(teacher = teacher != null)
        background = practice.options.backgroundListening
        val id = ++take
        engine.start(TakeRequest(passage, practice.options.checkGroups, background, record = true)) { event ->
            when {
                take == id && reciter != null -> receive(event)

                // The take was thrown away while its last words were still being written.
                event is RecitationEvent.Recorded -> event.recording.delete()
            }
        }
    }

    fun stop() {
        if (phase != Phase.LISTENING) return
        metrics.stop()
        teacher?.finish()
        phase = Phase.FINISHING
        reciter?.stop()
    }

    fun close() {
        take++
        reciter?.cancel()
        reciter = null
        current = null
        heard = null
        latest = null
        expiredNote = null
        selected = null
        metrics = TakeMetrics()
        // The review goes, and the voice with it: it is kept for this review alone.
        listOfNotNull(review?.recording, recording).forEach { it.delete() }
        recording = null
        review = null
        evidence.clear()
        teacher = null
        recognized = false
        candidates = emptyList()
        doubts.clear()
        similar = emptyList()
        warnings = emptyMap()
        phase = Phase.IDLE
    }

    /** «تجاوز»: shows the missed word and what was heard after it, and goes on. */
    fun skip() {
        val word = stopped?.word ?: return
        teacher?.skip()
        evidence.concede(word)
        obey(Teacher.Turn.RELEASED)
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
                search(event)
            }

            is Heard -> {
                follow(event)
            }

            is RecitationEvent.Withdrawn -> {
                val words = event.words.flatMapTo(mutableSetOf(), ::withdrawnWords)
                metrics.withdraw(words)
                evidence.withdraw(words, practice)
                // Otherwise the next decision of the teacher would show them again.
                heard = heard?.takeUnless { it.second in words }
            }

            is Check -> {
                checkWord(event)
            }

            RecitationEvent.StopRequested -> {
                finish()
            }

            RecitationEvent.ScreenOnly -> {
                background = false
            }

            is RecitationEvent.Recorded -> {
                recording = event.recording
            }

            RecitationEvent.Ended -> {
                reciter = null
                warnings = warnings.filterValues { !it.provisional }
                // A note on how the word sounded does not say that it was left out before.
                val noted = warnings.values.filter { isMemorizationNote(it.kind) }.mapTo(mutableSetOf()) { it.word }
                val missed = (teacher?.missed.orEmpty() - noted).mapKeys { (word, _) -> "missed:$word" }
                review = TakeReview(metrics.summary(similar), warnings + missed, metrics.evidence, recording)
                recording = null
                phase = Phase.REVIEW
            }

            is Failure -> {
                reciter = null
                recording?.delete()
                recording = null
                failure = event
                phase = Phase.FAILED
            }
        }
    }

    private fun search(event: RecitationEvent.Searching) {
        current = null
        located = false
        // Before the first word of a passage they come from silence: it is known where the reader will begin.
        candidates = event.candidates.takeIf { it.size > 1 && (selected == null || recognized) }.orEmpty()
        doubts.add(candidates)
        if (!event.held) {
            teacher?.lost()
            suspicions.lost()
        }
        val here = event.places.takeIf { selected == null && stopped == null }?.onlyWordIn(practice.words) ?: return
        current = here
        candidates = emptyList()
        evidence.uncover(here, practice)
    }

    /** Only the observed span is evidence. A new lock after a skip must leave the gap hidden. */
    private fun follow(event: Heard) {
        val word = printedWord(event.surah, event.ayah, event.word)?.takeIf { it in scope } ?: return
        val start = printedWord(event.startSurah, event.startAyah, event.startWord)
        val first =
            when {
                start == null || start !in scope || start.after(word) -> word
                start.ayah == BAQARAH_OPENING -> WordRef(start.ayah, 1)
                else -> start
            }
        candidates = emptyList()
        recognized = true
        if (word != heard?.second) heardWords++
        heard = first to word
        located = true
        similar = (similar + doubts.settle(first.ayah, word.ayah)).distinct()
        metrics.observe(first, word)
        obey(teacher?.heard(first, word) ?: Teacher.Turn.NONE)
        if (teacher == null && suspicions.move(word)) {
            // As if Tilawa had called them due.
            val overdue = suspicions.overdue(word).filter { it.event.id !in warnings }
            overdue.forEach { checkWord(it.event.copy(provisional = true)) }
        }
    }

    /** Also shows where the voice was last: it may already be on the next page, or say nothing more after a stop. */
    private fun obey(turn: Teacher.Turn) {
        when (turn) {
            Teacher.Turn.NONE -> {}

            Teacher.Turn.STOPPED -> {
                val missed = stopped?.word ?: return
                evidence.hold(missed, practice)
                reciter?.alert(vibrate = practice.options.vibration)
            }

            Teacher.Turn.PASSED -> {
                evidence.drop()
            }

            Teacher.Turn.RELEASED -> {
                evidence.release(practice)
            }
        }
        val limit = stopped?.word
        val (first, word) = heard ?: return
        // The current word is always drawn: past the missed one it would tell the reader what to read.
        current = word.takeIf { located && (limit == null || limit.after(word)) }
        evidence.hear(first, word, limit, practice)
    }

    private fun checkWord(event: Check) {
        val word = printedWord(event.surah, event.ayah, event.word)?.takeIf { it in scope }
        if (word != null) {
            val turn = teacher?.check(event, word)
            if (turn == null) {
                suspicions.check(event, word)
            } else if (turn != Teacher.Turn.NONE) {
                obey(turn)
            }
        }
        if (!event.confirmed && !event.provisional) {
            warnings = warnings.settle(event, word)
        } else if (word != null) {
            val note = Warning(word, event.errorClass, event.provisional, event.slip, event.madd)
            warnings = warnings.withNote(event.id, note)
            if (event.id !in warnings) return
            // The teacher has already said so, for longer than a note stays.
            if (word !in teacher?.missed.orEmpty()) latest = event.id
            if (phase == Phase.LISTENING && felt.add(note) && practice.options.vibration) reciter?.nudge()
        }
    }
}

/** A note goes when Tilawa takes it back, and when it is in doubt again about something else. */
private fun Map<String, Warning>.settle(
    event: Check,
    word: WordRef?,
): Map<String, Warning> {
    val same = this[event.id]?.let { it.word == word && it.kind == event.errorClass } == true
    return if (event.suspected && same) this else this - event.id
}

/**
 * Starts at once, except for a reader who has not read yet what a take does, what it downloads and that it is recorded
 * until its review closes.
 */
internal fun Recitation.recite(
    engine: Reciter,
    passage: Passage? = null,
    follow: Boolean = false,
) {
    if (active) return
    choose(Recitation.Phase.INTRO)
    proposal = passage to follow
    if (practice.options.recordingIntroduced) accept(engine)
}

/** The reader has read the introduction. */
internal fun Recitation.accept(engine: Reciter) = start(engine, proposal.first, proposal.second)

/** The same stretch again, from the review. */
internal fun Recitation.retry(engine: Reciter) {
    val range = repeatRange
    // Reciting a passage again is no sign of weakness; going back to an ayah that went wrong in it is.
    val wrong =
        review
            ?.report
            ?.warnings
            .orEmpty()
            .filter { isMemorizationNote(it.kind) }
    practice.retryAyahs(wrong.mapNotNull { AyahKey.parse(it.ayah) }.distinct())
    close()
    choose()
    start(engine, range, follow = true)
}

/** Asked for from outside the page. The notification is there a moment before the microphone. */
private fun Recitation.finish() = if (phase == Recitation.Phase.LOADING) close() else stop()

/** Ends a take that is running; a review or a failure stays open. */
internal fun Recitation.interrupt() {
    if (active) close()
}

/** The app left the screen. A take still being prepared cannot open the microphone from there. */
internal fun Recitation.leaveScreen() {
    if (!background || phase == Recitation.Phase.LOADING) interrupt()
}

/**
 * Ends a take nobody recites to while the app is off the screen, so a forgotten one does not keep the microphone and
 * the battery. The review is there when the reader comes back.
 */
internal suspend fun Recitation.finishWhenSilent() {
    var heard = heardWords
    var quiet = Duration.ZERO
    while (phase == Recitation.Phase.LISTENING) {
        delay(SilenceCheck)
        quiet = if (heardWords == heard) quiet + SilenceCheck else Duration.ZERO
        heard = heardWords
        if (quiet >= SilenceLimit) stop()
    }
}

private val SilenceCheck = 15.seconds
private val SilenceLimit = 5.minutes

/**
 * Tilawa takes no hint about the page on screen. When a free take fits several places and just one of them is on
 * this page, show the word there meanwhile. It is no evidence: the review and page turns wait for a lock.
 */
private fun List<RecitationLocation>.onlyWordIn(page: List<WordRef>): WordRef? =
    mapNotNull { printedWord(it.surah, it.ayah, it.word) }
        .filter { it in page }
        .distinctBy { it.ayah }
        .singleOrNull()

/**
 * Two differences between Tilawa's reference and the printed word boxes: the latter count four introductory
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

/** The printed words Tilawa takes back with one of its own: at 2:1 also the basmala, which its one word uncovered. */
private fun withdrawnWords(place: RecitationLocation): List<WordRef> {
    val word = printedWord(place.surah, place.ayah, place.word) ?: return emptyList()
    return if (word.ayah == BAQARAH_OPENING) (1..word.word).map { WordRef(word.ayah, it) } else listOf(word)
}

private val BAQARAH_OPENING = AyahKey(2, 1)
private val HIJR_JOIN = AyahKey(15, 7)
private const val BASMALA_WORDS = 4
