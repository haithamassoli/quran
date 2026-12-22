package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * A fresh exercise on each page turn. Only decisions the reader wants to keep go to DataStore.
 *
 * Keep deliberate reveals (ayah marker, buttons, recitation) separate from hints (tap or stroke):
 * the page draws peeks in the tint colour, so the reader sees where they needed a hint.
 */
internal class Memorization(
    val page: Int,
    val words: List<WordRef>,
    initial: MemorizationPreferences,
    ongoing: Recitation? = null,
    private val save: (MemorizationPreferences) -> Unit,
) {
    var options by mutableStateOf(initial)
        private set
    val recitation = ongoing ?: Recitation(this)
    private val revealed = mutableStateSetOf<WordRef>()
    var choosingColor by mutableStateOf<WordRef?>(null)
    var comparison by mutableStateOf<ComparisonRequest?>(null)
    val covered get() = comparison != null || choosingColor != null
    private val peeks = mutableStateMapOf<WordRef, Hint>()

    /**
     * Grows each time the reader goes on with the exercise: a hint, a stroke, an ayah's number, ＋ or −. The controls
     * that float over the page give way to it then ([PracticeOverPage]). The eye does not count: it is one of them.
     */
    var recalls by mutableIntStateOf(0)
        private set

    /** The marks of this page's words; every change is saved with the other preferences. */
    val marks =
        PracticeMarks(page, words, initial.marks, { options }, ::configure)

    fun visible(word: WordRef): Boolean = word in revealed || peeking(word)

    /** Shown only for a moment, or while its colour is chosen, not revealed by the reader. */
    fun peeking(word: WordRef): Boolean = (word in peeks || word == choosingColor) && word !in revealed

    /** «إخفاء أرقام الآيات» keeps the number of an ayah from sight and touch until the whole ayah shows. */
    fun numberShown(ayah: AyahKey): Boolean = !options.hideNumbers || words.none { it.ayah == ayah && !visible(it) }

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
        peeks.clear()
        choosingColor = null
    }

    fun peek(
        word: WordRef,
        scope: CoroutineScope,
    ) {
        val hint = Hint()
        hint.show(word)
        hint.release(scope)
    }

    /** One timer per gesture. A later stroke can take over some words while the rest of this one expires. */
    inner class Hint {
        private val requested = mutableSetOf<WordRef>()

        fun show(word: WordRef) {
            recalls++
            if (!visible(word)) {
                requested.add(word)
                recitation.metrics.hint(word)
            }
            if (word !in revealed) peeks[word] = this
        }

        fun release(scope: CoroutineScope) {
            recordHints(requested)
            scope.launch {
                delay(PEEK_MILLIS)
                peeks.entries.removeAll { it.value === this@Hint }
            }
        }
    }

    /** Whether the word was hidden until now. */
    fun reveal(word: WordRef): Boolean = revealed.add(word)

    fun setPageVisible(
        visible: Boolean,
        passage: List<WordRef> = words,
    ) {
        peeks.clear()
        if (visible) revealed.addAll(passage) else revealed.removeAll(passage.toSet())
    }

    fun toggle(ayah: AyahKey) {
        recalls++
        val group = words.filter { it.ayah == ayah }
        if (group.all { it in revealed }) {
            revealed.removeAll(group)
        } else {
            retryAyahs(listOf(ayah))
            group.filterNot(::visible).forEach(recitation.metrics::hint)
            revealed.addAll(group)
        }
        group.forEach(peeks::remove)
    }

    /** The show (`forward`) and hide buttons: the next hidden ayah or word, or the last revealed one. */
    fun step(forward: Boolean) {
        recalls++
        val target = if (forward) words.firstOrNull { it !in revealed } else words.lastOrNull { it in revealed }
        target ?: return
        val group = if (options.byWord) listOf(target) else words.filter { it.ayah == target.ayah }
        if (forward) revealed.addAll(group) else revealed.removeAll(group.toSet())
        group.forEach(peeks::remove)
    }

    /** ＋ or − held: the whole page. */
    fun stepWholePage(forward: Boolean) {
        recalls++
        setPageVisible(forward)
    }

    /** The page's ayahs whose words on this page the reader has revealed entirely. */
    val revealedAyahs: Set<AyahKey>
        get() = words.groupBy { it.ayah }.filterValues { group -> group.all { it in revealed } }.keys

    /** Every word of the page revealed, not peeked: what the eye of the top row hides again ([toggleWholePage]). */
    val wholePageShown: Boolean
        get() = words.isNotEmpty() && revealed.containsAll(words)
}

/**
 * The eye of the top row: covers the whole page when all of it shows, and otherwise shows all of it, so one tap
 * always checks the page and the next one starts the recall over.
 */
internal fun Memorization.toggleWholePage() {
    setPageVisible(!wholePageShown)
}

/**
 * The word whose card a screen reader opens from the step row, since it cannot hold a word on the page drawn
 * without a node per word: the next hidden word, the one the reader is recalling.
 */
internal fun Memorization.nextHiddenWord(): WordRef? = words.firstOrNull { !visible(it) }

/** «أظهر الآية» of a word's card: like a tap on the ayah number, but never hides an ayah already shown. */
internal fun Memorization.showAyah(ayah: AyahKey) {
    if (ayah !in revealedAyahs && words.any { it.ayah == ayah }) toggle(ayah)
}

/** The آية/كلمة toggle beside the step buttons: the same saved setting as «إظهار كلمة كلمة». */
internal fun Memorization.stepByWord(byWord: Boolean) {
    if (options.byWord != byWord) configure(options.copy(byWord = byWord))
}

/** An interval as the reader reads it, `١٫٥`, with the Arabic decimal separator: the automatic scroll's speed. */
internal fun secondsLabel(tenths: Int): String = decimalLabel(tenths / TENTHS_PER_SECOND)

internal fun decimalLabel(value: Double): String =
    value
        .toString()
        .removeSuffix(".0")
        .replace('.', ARABIC_DECIMAL_SEPARATOR)
        .withArabicIndicDigits()

private const val TENTHS_PER_SECOND = 10.0
private const val ARABIC_DECIMAL_SEPARATOR = '\u066B'

private const val PEEK_MILLIS = 2000L

/**
 * The exercise of the page on screen, kept while the reader visits another screen (the settings, from the menu)
 * and comes back, when the reader rebuilds it. A page turn starts a fresh exercise.
 */
internal class PracticeSessions(
    private val options: () -> MemorizationPreferences,
    private val save: (MemorizationPreferences) -> Unit,
) {
    private var current: Memorization? = null

    fun of(
        page: Int,
        words: List<WordRef>,
    ): Memorization {
        val latest = options()
        val kept = current?.takeIf { it.page == page && it.words == words }
        kept?.adopt(latest)
        // Changing pages replaces the manual exercise, but a voice take owns its microphone until stopped.
        val ongoing = current?.recitation
        return kept ?: Memorization(page, words, latest, ongoing, save).also {
            ongoing?.attach(it)
            current = it
        }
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
