package com.haithamassoli.aywabayan.core.practice

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.search.SimilarCard
import com.haithamassoli.aywabayan.core.search.SimilarPlace
import com.haithamassoli.aywabayan.core.search.SimilarTable

/** Words [first] to [last] of the mushaf that a take heard in one go. */
data class HeardStretch(
    val first: WordRef,
    val last: WordRef,
)

/** A place mixed with another like it. */
data class SimilarSlip(
    val from: AyahKey,
    /** Where the voice went on, or `null` when a word that tells [from] apart was missed there. */
    val to: AyahKey?,
    val card: SimilarCard,
)

/**
 * What a take says of the reader's similar passages: where the voice left one place and went on in its twin, and the
 * [missed] words that are the very ones the scholars tell two places apart by.
 *
 * The tracker knows a place by its words, so while the voice is on words two places share it can name the wrong one.
 * That is no slip of the reader. A move counts only when the voice was heard on words of its own in both places:
 * before the shared words or on a different one in the first, past them or on a different one in the second.
 * The reader who chose to recite the other place starts it at its first word, and that is no slip either.
 *
 * @param heard in the order they were read. @param withdrawn words the tracker took back.
 */
fun similarSlips(
    table: SimilarTable,
    heard: List<HeardStretch>,
    withdrawn: Set<WordRef>,
    missed: List<WordRef>,
): List<SimilarSlip> {
    val kept = heard.filterNot { it.first in withdrawn && it.last in withdrawn }
    val moves =
        kept
            .fold(mutableListOf<Reading>()) { readings, stretch ->
                val latest = readings.lastOrNull()
                if (latest?.goesOn(stretch) == true) latest.add(stretch) else readings += Reading(stretch, withdrawn)
                readings
            }.zipWithNext { left, entered -> table.move(left, entered) }
            .filterNotNull()
            // One who goes back to the right place has slipped once.
            .distinctBy { setOf(it.from, it.to) }
    val mixed = missed.mapNotNull { word -> table.confused(word)?.let { SimilarSlip(word.ayah, null, it) } }
    return moves + mixed.distinctBy { it.card }.filter { slip -> moves.none { it.card == slip.card } }
}

private fun SimilarTable.move(
    left: Reading,
    entered: Reading,
): SimilarSlip? {
    if (left.end.ayah == entered.start.ayah) return null
    return of(left.end.ayah).firstNotNullOfOrNull { card ->
        val from = card.placeOf(left.end.ayah)?.takeIf { left.leaves(it) }
        val to = card.places.firstOrNull { it.ayah != left.end.ayah && entered.enters(it, left.end, from) }
        if (from == null || to == null) null else SimilarSlip(from.ayah, to.ayah, card)
    }
}

/** Stretches that follow one another in the mushaf, or go back over what was read. */
private class Reading(
    stretch: HeardStretch,
    private val withdrawn: Set<WordRef>,
) {
    private val stretches = mutableListOf(stretch)
    val start = stretch.first
    val end get() = stretches.last().last

    fun add(stretch: HeardStretch) {
        stretches += stretch
    }

    fun goesOn(stretch: HeardStretch): Boolean {
        val again = stretches.any { stretch.first in it }
        val next = stretch.first.ayah == end.ayah.next() && stretch.first.word <= REACH + 1
        return again || next || stretch.first.ayah == end.ayah
    }

    private fun heard(word: WordRef) = word !in withdrawn && stretches.any { word in it }

    private fun tells(place: SimilarPlace) = place.different.any { heard(WordRef(place.ayah, it)) }

    /** The reader was at [place] beyond doubt and stopped inside or just after its words. */
    fun leaves(place: SimilarPlace): Boolean {
        val words = place.words ?: return tells(place)
        val before = stretches.any { it.first < WordRef(place.ayah, words.first) }
        return end.word in words.first..words.last + REACH && (before || tells(place))
    }

    /** The voice came into [place] after its first word, or right after it, as one who took it for [from] would. */
    fun enters(
        place: SimilarPlace,
        left: WordRef,
        from: SimilarPlace?,
    ): Boolean {
        val words = place.words ?: 1..Int.MAX_VALUE - REACH
        if (start.ayah == place.ayah) {
            val past = end.ayah > place.ayah || (end.ayah == place.ayah && end.word >= words.last + REACH)
            return start.word in words.first + 1..words.last + REACH && ((past && end !in withdrawn) || tells(place))
        }
        // The shared words end both ayahs, and the voice went on with the ayah after the other one.
        val finished = from?.words?.let { left.word >= it.last } == true
        val onward = start.ayah == place.ayah.next() && start.word <= REACH
        return finished && onward && end !in withdrawn && (end.ayah > start.ayah || end.word > REACH)
    }
}

private operator fun HeardStretch.contains(word: WordRef) = first <= word && word <= last

private operator fun WordRef.compareTo(other: WordRef) = compareValuesBy(this, other, WordRef::ayah, WordRef::word)

private fun AyahKey.next() = AyahKey.of(surah, ayah + 1) ?: AyahKey.of(surah + 1, 1)

/** The tracker hears in windows of a few words, so it sees a place left or entered a little late. */
private const val REACH = 2
