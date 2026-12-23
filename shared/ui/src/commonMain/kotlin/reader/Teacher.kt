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

    private val suspicions = Suspicions()
    private val skipped = mutableSetOf<WordRef>()
    private var returned = false

    /** The reader has read over the word again, and only the engine's doubt keeps the take there. */
    private var reread = false
    private var finishing = false
    private var past = 0

    /** What the take has to do after an event. */
    enum class Turn {
        NONE,
        STOPPED,
        PASSED,

        /** The stop is over without a retry, so what was heard since counts. */
        RELEASED,
    }

    fun check(
        event: Check,
        word: WordRef,
    ): Turn {
        val blocking = event.errorClass in Suspicions.BLOCKING
        val doubt = suspicions.check(event, word)
        val now = doubt.now
        return when {
            now != null -> {
                if (event.provisional && !answered(now)) halt(now.warning) else Turn.NONE
            }

            blocking && event.confirmed -> {
                // An omission is confirmed ayahs later: too late to send the reader back.
                if (event.errorClass ==
                    Suspicions.WRONG_WORD
                ) {
                    halt(Warning(word, event.errorClass, provisional = false))
                } else {
                    Turn.NONE
                }
            }

            // Withdrawn, or no longer of a kind to go back for.
            blocking || doubt.before != null -> {
                withdraw(doubt.before?.warning?.word ?: word, retried = doubt.before?.retried == true)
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
        val moved = suspicions.move(word)
        var turn = resume(first, word, moved)
        // One turn at a time: what was held since the last stop has to be shown before the next one covers its own.
        if (moved && turn == Turn.NONE) {
            for (suspicion in suspicions.overdue(word)) {
                if (!answered(suspicion)) halt(suspicion.warning).takeIf { it != Turn.NONE }?.let { turn = it }
            }
        }
        return turn
    }

    private fun answered(suspicion: Suspicions.Suspicion) =
        reread && suspicion.retried && suspicion.warning.word == stop?.word

    /** The tracker no longer knows the place. */
    fun lost() = suspicions.lost()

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
        if (stop?.word != word || suspicions.of(word).isNotEmpty()) return Turn.NONE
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

                reread && suspicions.of(target).isEmpty() -> {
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
        for (suspicion in suspicions.of(target)) suspicion.retried = true
    }

    private fun halt(warning: Warning): Turn {
        // One word at a time: a later one waits for this stop to end. An earlier one is where to go back to now.
        val waiting = stop?.let { !returned || warning.word.after(it.word) } == true
        if (finishing || waiting || warning.word in skipped) return Turn.NONE
        // The review shows it with what is certain: the take did stop here.
        val stopped = warning.copy(provisional = false)
        stop = stopped
        missed = missed + (stopped.word to stopped)
        returned = false
        reread = false
        past = 0
        return Turn.STOPPED
    }

    private companion object {
        /** The reader who goes on this long has not heard the teacher, or does not want to go back. */
        const val MOVED_ON = 10
    }
}
