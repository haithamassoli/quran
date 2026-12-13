package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * A fresh exercise on each page turn. Only decisions the reader wants to keep go to DataStore.
 *
 * A word the reader revealed (ayah button, stroke, auto reveal) and a word they only peeked at are kept apart:
 * the page draws peeks in the tint colour, so the reader sees where they needed a hint.
 */
internal class Memorization(
    val page: Int,
    val words: List<WordRef>,
    initial: MemorizationPreferences,
    private val save: (MemorizationPreferences) -> Unit,
    tourStart: CoachStep? = if (initial.introduced) null else CoachStep.entries.first(),
    tourMoved: (CoachStep?) -> Unit = {},
) {
    var options by mutableStateOf(initial)
        private set
    val recitation = Recitation(this)
    var playing by mutableStateOf(false)
    private val revealed = mutableStateSetOf<WordRef>()
    var choosingColor by mutableStateOf<WordRef?>(null)
    private val peeks = mutableStateSetOf<WordRef>()
    private val timers = mutableMapOf<WordRef, Job>()

    /** The first-visit tour, taught on this page from where the last page left it. Its end is remembered. */
    val tour =
        PracticeTour(tourStart, tourMoved) {
            if (!options.introduced) configure(options.copy(introduced = true))
        }

    /** The marks of this page's words; every change is saved with the other preferences. */
    val marks =
        PracticeMarks(page, words, initial.marks, { options }, ::configure) { tour.learned(CoachStep.MARK) }

    fun visible(word: WordRef): Boolean = word in revealed || peeking(word)

    /** Shown only for a moment, or while its colour is chosen, not revealed by the reader. */
    fun peeking(word: WordRef): Boolean = (word in peeks || word == choosingColor) && word !in revealed

    fun configure(value: MemorizationPreferences) {
        options = value
        save(value)
    }

    /**
     * Takes preferences changed elsewhere (the settings screen) without saving them again. Also called when the
     * reader comes back to this exercise: hints that were showing then have lost their timers, so they go.
     */
    fun adopt(value: MemorizationPreferences) {
        options = value
        marks.sync(value.marks)
        tour.sync(value.introduced)
        timers.values.forEach(Job::cancel)
        timers.clear()
        peeks.clear()
        choosingColor = null
    }

    fun peek(
        word: WordRef,
        scope: CoroutineScope,
    ) {
        timers.remove(word)?.cancel()
        peeks.add(word)
        timers[word] =
            scope.launch {
                delay(PEEK_MILLIS)
                peeks.remove(word)
                timers.remove(word)
            }
        tour.learned(CoachStep.PEEK)
    }

    fun reveal(word: WordRef) {
        playing = false
        revealed.add(word)
    }

    fun setPageVisible(
        visible: Boolean,
        passage: List<WordRef> = words,
    ) {
        playing = false
        peeks.clear()
        if (visible) revealed.addAll(passage) else revealed.removeAll(passage.toSet())
    }

    fun toggle(ayah: AyahKey) {
        playing = false
        val group = words.filter { it.ayah == ayah }
        if (group.all { it in revealed }) {
            revealed.removeAll(group)
        } else {
            revealed.addAll(group)
        }
        peeks.removeAll(group)
        tour.learned(CoachStep.AYAH)
    }

    /** The show (`forward`) and hide buttons: the next hidden ayah or word, or the last revealed one. */
    fun step(forward: Boolean) {
        playing = false
        val target = if (forward) words.firstOrNull { it !in revealed } else words.lastOrNull { it in revealed }
        tour.learned(CoachStep.STEP)
        target ?: return
        val group = if (options.byWord) listOf(target) else words.filter { it.ayah == target.ayah }
        if (forward) revealed.addAll(group) else revealed.removeAll(group.toSet())
        peeks.removeAll(group.toSet())
    }

    fun advance() {
        words.firstOrNull { it !in revealed }?.let { revealed.add(it) }
        if (revealed.size == words.size) playing = false
    }

    /** Moves the auto reveal interval to the next half second, slower or faster, even while it plays. */
    fun pace(slower: Boolean) {
        configure(options.copy(tenths = paced(options.tenths, slower)))
    }
}

/** The next half second from [tenths]: values saved before the half-second steps snap to the grid. */
internal fun paced(
    tenths: Int,
    slower: Boolean,
): Int {
    val next = if (slower) (tenths / PACE_STEP + 1) * PACE_STEP else (tenths - 1) / PACE_STEP * PACE_STEP
    return next.coerceIn(PACE_STEP, MAX_TENTHS)
}

/** The interval as the reader reads it: `١٫٥`, with the Arabic decimal separator. */
internal fun secondsLabel(tenths: Int): String =
    (tenths / TENTHS_PER_SECOND)
        .toString()
        .removeSuffix(".0")
        .replace('.', ARABIC_DECIMAL_SEPARATOR)
        .withArabicIndicDigits()

private const val TENTHS_PER_SECOND = 10.0
private const val ARABIC_DECIMAL_SEPARATOR = '\u066B'
private const val PACE_STEP = 5
private const val MAX_TENTHS = 50

private const val PEEK_MILLIS = 2000L

/**
 * The exercise of the page on screen, kept while the reader visits another screen (the settings, from the menu)
 * and comes back, when the reader rebuilds it. A page turn starts a fresh exercise; the tour goes on where it was.
 */
internal class PracticeSessions(
    private val options: () -> MemorizationPreferences,
    private val save: (MemorizationPreferences) -> Unit,
) {
    private var current: Memorization? = null
    private var tourStep = CoachStep.entries.first()

    fun of(
        page: Int,
        words: List<WordRef>,
    ): Memorization {
        val latest = options()
        val kept = current?.takeIf { it.page == page && it.words == words }
        kept?.adopt(latest)
        return kept ?: Memorization(page, words, latest, save, tourStep.takeUnless { latest.introduced }) {
            tourStep = it ?: CoachStep.entries.first()
        }.also { current = it }
    }
}

internal class PracticeTaps(
    private val practice: Memorization,
    private val scope: CoroutineScope,
    private val timeout: Long,
    private val clock: TimeSource = TimeSource.Monotonic,
) {
    private var previous: WordRef? = null
    private var lastTap: TimeMark = clock.markNow()

    fun tap(hit: PageHit?) {
        val word = (hit as? PageHit.Word)?.word
        if (word != null && word == previous && lastTap.elapsedNow().inWholeMilliseconds <= timeout) {
            practice.marks.toggle(word)
            previous = null
        } else {
            previous = word
            lastTap = clock.markNow()
            when (hit) {
                is PageHit.Word -> practice.peek(hit.word, scope)
                is PageHit.Ayah -> practice.toggle(hit.ayah)
                null -> Unit
            }
        }
    }
}
