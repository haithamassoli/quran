package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.practice.isMemorizationNote
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Check

/**
 * The words Tilawa suspects were left out or changed, until it decides. In a take that finds its place by itself it
 * decides on an omission only ayahs later, or after «إنهاء»: too late to go back, or to feel what it was about. So the
 * words the voice reads past such a word count too.
 *
 * The web app has the same rules in `suspicions.ts` (apps/web); change both. Words are the printed ones ([printedWord]).
 */
internal class Suspicions {
    private val open = mutableMapOf<String, Suspicion>()
    private var run = 0
    private var last: WordRef? = null

    /** The word before the tracker's latest move to another than the next one. */
    private var leftFrom: WordRef? = null

    class Suspicion(
        /** The doubt as it came. */
        val event: Check,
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

    /** What was suspected under the id of a decision [before] it, and what is suspected [now]. */
    class Change(
        val before: Suspicion?,
        val now: Suspicion?,
    )

    fun check(
        event: Check,
        word: WordRef,
    ): Change {
        val before = open.remove(event.id)
        if (!event.suspected || event.errorClass !in BLOCKING) return Change(before, null)
        val warning = Warning(word, event.errorClass, provisional = true)
        // Tilawa can change its mind about what is wrong under the same id.
        val now =
            before?.takeIf { it.warning == warning }
                ?: Suspicion(event, warning, before?.run ?: run, leftFrom, last)
        open[event.id] = now
        return Change(before, now)
    }

    /** The voice is at [word]. False when it was there already. */
    fun move(word: WordRef): Boolean {
        if (word == last) return false
        if (!word.follows(last)) leftFrom = last
        last = word
        run++
        return true
    }

    /** Counts [word], which the voice has just moved to: the omissions it has gone on after for long enough. */
    fun overdue(word: WordRef): List<Suspicion> =
        open.values.filter { suspicion ->
            val missed = suspicion.warning
            if (!word.after(missed.word)) {
                suspicion.past = 0
            } else if (missed.kind != WRONG_WORD && suspicion.run >= SETTLED) {
                suspicion.past++
            }
            suspicion.past >= PAST
        }

    fun of(word: WordRef): List<Suspicion> = open.values.filter { it.warning.word == word }

    /** The tracker no longer knows the place. */
    fun lost() {
        run = 0
    }

    companion object {
        const val WRONG_WORD = "wrong_word"
        private const val OMITTED = "omitted_word"

        /** What leaves a word to go back to. An added word or a pronunciation note does not. */
        val BLOCKING = setOf(WRONG_WORD, OMITTED, "skipped_passage")

        /** Before this many words the tracker may still be settling on the place: what it misses there means little. */
        private const val SETTLED = 3

        /** Words heard after an omission before it counts as one, when the engine has not called it due. */
        private const val PAST = 2
    }
}

/**
 * Keeps [note], unless a surer one already says it. A word that was left out or changed has no sound to judge: Tilawa
 * now and then notes one all the same, before it decides on the word or after. It can also decide the same thing again
 * under another id.
 *
 * With «وضع المعلّم» this also refuses a note on the sound of a word that was changed, and is right once the reader has
 * gone back to it. It is lost on purpose: the word is in the review already, for more than its sound.
 */
internal fun Map<String, Warning>.withNote(
    id: String,
    note: Warning,
): Map<String, Warning> {
    val others = this - id
    val sure = others.values.filter { it.word == note.word && !it.provisional }
    val refused =
        if (isMemorizationNote(note.kind)) {
            note.provisional && sure.any { it.kind == note.kind }
        } else {
            sure.any { it.kind in Suspicions.BLOCKING || (note.provisional && it.kind == note.kind) }
        }
    if (refused) return others
    val silent = !note.provisional && note.kind in Suspicions.BLOCKING
    val kept =
        others.filterValues {
            it.word != note.word || (it.kind != note.kind && !(silent && !isMemorizationNote(it.kind)))
        }
    return kept + (id to note)
}

/**
 * What a reader has to feel: a mistake in the words, once for each word, also when Tilawa takes one back and finds it
 * again. The notes on pronunciation are wrong too often to disturb them, and with [teacher], «وضع المعلّم» has its own
 * alert for what it sends the reader back to.
 */
internal class FeltMistakes(
    private val teacher: Boolean,
) {
    private val words = mutableSetOf<WordRef>()

    /** Whether to vibrate for [note], which counts as felt from then on. */
    fun add(note: Warning): Boolean {
        val alerted = teacher && note.kind in Suspicions.BLOCKING
        return isMemorizationNote(note.kind) && !alerted && words.add(note.word)
    }
}

/** The next word of the ayah, or the first of the next ayah. */
private fun WordRef.follows(before: WordRef?) =
    before != null && ayah.surah == before.ayah.surah &&
        if (word == 1) ayah.ayah == before.ayah.ayah + 1 else ayah == before.ayah && word == before.word + 1
