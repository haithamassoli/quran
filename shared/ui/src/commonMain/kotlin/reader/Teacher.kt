package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Check

/**
 * «وضع المعلّم»: a take stops at a missed word, as a teacher would, until the reader has gone back and read it. Only
 * the page stops: the recognition session and the microphone go on, since a new session would first have to find the
 * reader again.
 *
 * The web app has the same rules in `teacher.ts` (apps/web); change both. Words are the printed ones ([printedWord]).
 */
internal class Teacher {
    /** Where to go back to, while the take waits there. */
    var stop by mutableStateOf<Warning?>(null)
        private set

    /** Every word the take stopped at. It stays in the review after a good retry: the reader did miss it. */
    var missed by mutableStateOf(emptyMap<WordRef, Warning>())
        private set

    private val open = mutableMapOf<String, Suspicion>()
    private val skipped = mutableSetOf<WordRef>()
    private var returned = false

    /** The reader has read over the word again, and only the engine's doubt keeps the take there. */
    private var reread = false
    private var finishing = false
    private var past = 0
    private var run = 0
    private var last: WordRef? = null

    /** The word before the tracker's latest move to another than the next one. */
    private var leftFrom: WordRef? = null

    /** What the take has to do after an event. */
    enum class Turn {
        NONE,
        STOPPED,
        PASSED,

        /** The stop is over without a retry, so what was heard since counts. */
        RELEASED,
    }

    private class Suspicion(
        val warning: Warning,
        val run: Int,
        leftFrom: WordRef?,
        noticedAt: WordRef?,
    ) {
        /**
         * The words heard past it. The one it was noticed at counts too, for a reader who pauses soon after, but only
         * if the tracker came to it from the word before the missed one: after any other jump it may still be settling.
         */
        var past =
            if (warning.kind == OMITTED && warning.word.follows(leftFrom) && noticedAt?.after(warning.word) == true) {
                1
            } else {
                0
            }

        /** The reader has gone back since. Reading over the word answers this doubt; only a new one stops them. */
        var retried = false
    }

    fun check(
        event: Check,
        word: WordRef,
    ): Turn {
        val warning = Warning(word, event.errorClass, provisional = false)
        val blocking = event.errorClass in BLOCKING
        val doubt = open.remove(event.id)
        return when {
            blocking && event.suspected -> {
                // Tilawa can change its mind about what is wrong under the same id.
                val suspicion =
                    doubt?.takeIf { it.warning == warning } ?: Suspicion(warning, doubt?.run ?: run, leftFrom, last)
                open[event.id] = suspicion
                if (event.provisional && !answered(suspicion)) halt(warning) else Turn.NONE
            }

            blocking && event.confirmed -> {
                // An omission is confirmed ayahs later: too late to send the reader back.
                if (event.errorClass == WRONG_WORD) halt(warning) else Turn.NONE
            }

            // Withdrawn, or no longer of a kind to go back for.
            blocking || doubt != null -> {
                withdraw(doubt?.warning?.word ?: word, retried = doubt?.retried == true)
            }

            else -> {
                Turn.NONE
            }
        }
    }

    /** The words [first] to [word] were just heard in one go. */
    fun heard(
        first: WordRef,
        word: WordRef,
    ): Turn {
        // The tracker may also correct where the words began, which counts for the retry alone.
        val moved = word != last
        if (moved && !word.follows(last)) leftFrom = last
        last = word
        if (moved) run++
        var turn = resume(first, word, moved)
        // One turn at a time: what was held since the last stop has to be shown before the next one covers its own.
        if (moved && turn == Turn.NONE) {
            for (suspicion in open.values) {
                if (overdue(suspicion, word)) halt(suspicion.warning).takeIf { it != Turn.NONE }?.let { turn = it }
            }
        }
        return turn
    }

    /** Counts the words heard past [suspicion], and tells whether they are enough to stop the reader. */
    private fun overdue(
        suspicion: Suspicion,
        word: WordRef,
    ): Boolean {
        val missed = suspicion.warning
        if (!word.after(missed.word)) {
            suspicion.past = 0
        } else if (missed.kind != WRONG_WORD && suspicion.run >= SETTLED) {
            suspicion.past++
        }
        return suspicion.past >= PAST && !answered(suspicion)
    }

    private fun answered(suspicion: Suspicion) = reread && suspicion.retried && suspicion.warning.word == stop?.word

    /** The tracker no longer knows the place. */
    fun lost() {
        run = 0
    }

    /** The reader goes on without the word, which will not stop this take again. */
    fun skip() {
        stop?.let { skipped.add(it.word) }
        stop = null
    }

    /** After «إنهاء» the engine still takes notes back, but there is nobody left to stop. */
    fun finish() {
        finishing = true
    }

    private fun withdraw(
        word: WordRef,
        retried: Boolean,
    ): Turn {
        if (stop?.word != word || open.values.any { it.warning.word == word }) return Turn.NONE
        return when {
            // Before the reader ever went back: the engine was wrong, not the reader.
            !returned -> {
                if (!retried) missed = missed - word
                stop = null
                Turn.RELEASED
            }

            // The decision on a retry comes after its words, and after the last word of a passage nothing else comes.
            reread -> {
                stop = null
                Turn.PASSED
            }

            else -> {
                Turn.NONE
            }
        }
    }

    private fun resume(
        first: WordRef,
        word: WordRef,
        moved: Boolean,
    ): Turn {
        val target = stop?.word
        // Only a span that runs over the word and past it counts: the tracker also reaches the word, and then jumps over
        // it, when the reader leaves it out again.
        if (target != null) reread = returned && word.after(target) && (reread || !first.after(target))
        val turn =
            when {
                target == null -> {
                    Turn.NONE
                }

                !word.after(target) -> {
                    if (moved) goBack(target)
                    Turn.NONE
                }

                reread && open.values.none { it.warning.word == target } -> {
                    Turn.PASSED
                }

                moved && ++past >= MOVED_ON -> {
                    // The engine still doubts the word, and would stop the reader at it with every next one.
                    skipped.add(target)
                    Turn.RELEASED
                }

                else -> {
                    Turn.NONE
                }
            }
        if (turn != Turn.NONE) stop = null
        return turn
    }

    private fun goBack(target: WordRef) {
        returned = true
        past = 0
        for (suspicion in open.values) if (suspicion.warning.word == target) suspicion.retried = true
    }

    private fun halt(warning: Warning): Turn {
        // One word at a time: a later one waits for this stop to end. An earlier one is where to go back to now.
        val waiting = stop?.let { !returned || warning.word.after(it.word) } == true
        if (finishing || waiting || warning.word in skipped) return Turn.NONE
        stop = warning
        missed = missed + (warning.word to warning)
        returned = false
        reread = false
        past = 0
        return Turn.STOPPED
    }

    private companion object {
        const val WRONG_WORD = "wrong_word"
        const val OMITTED = "omitted_word"

        /** An added word or a pronunciation note leaves nothing to go back to: both stay plain notes. */
        val BLOCKING = setOf(WRONG_WORD, OMITTED, "skipped_passage")

        /** Before this many words the tracker may still be settling on the place: what it misses there means little. */
        const val SETTLED = 3

        /** Words heard after an omission before it stops the reader, when the engine has not called it due. */
        const val PAST = 2

        /** The reader who goes on this long has not heard the teacher, or does not want to go back. */
        const val MOVED_ON = 10
    }
}

/** The next word of the ayah, or the first of the next ayah. */
private fun WordRef.follows(before: WordRef?) =
    before != null && ayah.surah == before.ayah.surah &&
        if (word == 1) ayah.ayah == before.ayah.ayah + 1 else ayah == before.ayah && word == before.word + 1
