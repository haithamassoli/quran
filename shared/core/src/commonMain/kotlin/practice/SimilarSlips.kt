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
 * The tracker knows a place by its words, so while the voice is on words two places share it can name the wrong one,
 * and it goes back over what was read to look for the right one. That is no slip of the reader. A move counts only
 * when the voice was heard on words of its own in both places: before the shared words or on a different one in the
 * first, past them or on a different one in the second. The reader who read the first place and chose the other
 * starts it at its beginning, and that is no slip either.
 *
 * @param heard as the tracker named them, in order, also outside the passage of the take: a reader who mixes two
 * places goes on in the other. @param withdrawn words the tracker took back.
 */
fun similarSlips(
    table: SimilarTable,
    heard: List<HeardStretch>,
    withdrawn: Set<WordRef>,
    missed: List<WordRef>,
): List<SimilarSlip> {
    val readings = mutableListOf<Reading>()
    for (stretch in heard) {
        if (stretch.first in withdrawn && stretch.last in withdrawn) continue
        val latest = readings.lastOrNull()
        if (latest?.goesOn(stretch) == true && !table.leadsBack(latest.end, stretch.first)) {
            latest.add(stretch)
        } else {
            readings += Reading(stretch, withdrawn)
        }
    }
    val moves =
        readings
            .zipWithNext()
            // Words read before are where the tracker looks for a voice it is losing, not where the reader is.
            .filterIndexed { index, (left) -> readings.take(index).none { left.end in it } }
            .mapNotNull { (left, entered) -> table.move(left, entered) }
            // One who goes back to the right place has slipped once.
            .distinctBy { setOf(it.from, it.to) }
    val mixed = missed.mapNotNull { word -> table.confused(word)?.let { SimilarSlip(word.ayah, null, it) } }
    return moves + mixed.distinctBy { it.card }.filter { slip -> moves.none { it.card == slip.card } }
}

/**
 * Whether [to], a word already read, is in the middle of a twin of the place that [end] is in. One who repeats what
 * they read starts an ayah at its beginning.
 */
private fun SimilarTable.leadsBack(
    end: WordRef,
    to: WordRef,
) = to.ayah != end.ayah &&
    to.word > REACH + 1 &&
    of(end.ayah).any { card -> card.placeOf(end.ayah)?.nears(end) == true && card.placeOf(to.ayah)?.nears(to) == true }

private fun SimilarTable.move(
    left: Reading,
    entered: Reading,
): SimilarSlip? {
    if (left.end.ayah == entered.start.ayah) return null
    return of(left.end.ayah).firstNotNullOfOrNull { card ->
        val from = card.placeOf(left.end.ayah)?.takeIf { left.leaves(it) } ?: return@firstNotNullOfOrNull null
        val others = card.places.filter { it.ayah != from.ayah }
        others
            .firstOrNull { entered.enters(it, left, from) || entered.follows(it, left.end, from) }
            ?.let { SimilarSlip(from.ayah, it.ayah, card) }
    }
}

/** Stretches that follow one another in the mushaf, or go back over what was read. */
private class Reading(
    stretch: HeardStretch,
    private val withdrawn: Set<WordRef>,
) {
    /** Those that overlap are one: the tracker hears in windows, and names each of them. */
    private val stretches = mutableListOf(stretch)
    val start = stretch.first

    /**
     * The furthest word: the tracker going back over the words before it does not leave it. A stretch that comes from one
     * ayah into the next is the reader, who reads them again and is only there now. Within one ayah the two look alike,
     * so a slip in an ayah read again alone is missed.
     */
    var end = stretch.last
        private set

    fun add(stretch: HeardStretch) {
        val latest = stretches.last()
        if (stretch.first in latest || latest.first in stretch) {
            stretches[stretches.lastIndex] =
                HeardStretch(minOf(latest.first, stretch.first, Printed), maxOf(latest.last, stretch.last, Printed))
        } else {
            stretches += stretch
        }
        end = if (stretch.first.ayah < stretch.last.ayah) stretch.last else maxOf(end, stretch.last, Printed)
    }

    operator fun contains(word: WordRef) = stretches.any { word in it }

    fun goesOn(stretch: HeardStretch): Boolean {
        val again = stretch.first in this
        val next = stretch.first.ayah == end.ayah.next() && stretch.first.word <= REACH + 1
        return again || next || stretch.first.ayah == end.ayah
    }

    private fun tells(
        place: SimilarPlace,
        before: WordRef? = null,
    ) = place.different.any { number ->
        val word = WordRef(place.ayah, number)
        word !in withdrawn && (before == null || word < before) && word in this
    }

    /**
     * The reader was at [place] beyond doubt and stopped inside or just after its words. The last word proves nothing:
     * the tracker may have taken a word of the other place for it.
     */
    fun leaves(place: SimilarPlace): Boolean {
        val words = place.words ?: return tells(place, end)
        val before = stretches.any { it.first < WordRef(place.ayah, words.first) }
        return end.word in words.first..words.last + REACH && (before || tells(place, end))
    }

    /** The voice came into [place] after its first word, or right after it, as one who took it for [from] would. */
    fun enters(
        place: SimilarPlace,
        left: Reading,
        from: SimilarPlace,
    ): Boolean {
        if (start.ayah != place.ayah) return false
        val words = place.words ?: 1..Int.MAX_VALUE - REACH
        // Chosen, and heard a little late: the voice had come further in the first place than where this one starts.
        val chosen = start.word <= REACH + 1 && start.word - words.first < left.end.word - (from.words?.first ?: 1)
        val past = end.ayah > place.ayah || (end.ayah == place.ayah && end.word >= words.last + REACH)
        return !chosen &&
            start.word in words.first + 1..words.last + REACH &&
            // The tracker looks for a voice in what it heard before, and names a word of its own there too.
            ((past && end !in withdrawn) || (start !in left && tells(place)))
    }

    /**
     * The shared words end both ayahs, and the voice went on with the ayah after [place]. One who starts a surah chose
     * it, and a few ayahs further on the tracker had only lost the voice.
     */
    fun follows(
        place: SimilarPlace,
        left: WordRef,
        from: SimilarPlace,
    ): Boolean {
        val finished = from.words?.let { left.word >= it.last } == true
        val onward = start.ayah == place.ayah.next() && start.word <= REACH && start.ayah.ayah > 1
        val near = start.ayah.surah == left.ayah.surah && start.ayah.ayah - left.ayah.ayah in 1..NEAR
        return finished && onward && !near && end !in withdrawn && (end.ayah > start.ayah || end.word > REACH)
    }
}

private fun SimilarPlace.nears(word: WordRef) = words == null || word.word in words.first..words.last + REACH

private operator fun HeardStretch.contains(word: WordRef) = first <= word && word <= last

private val Printed = compareBy(WordRef::ayah, WordRef::word)

private operator fun WordRef.compareTo(other: WordRef) = Printed.compare(this, other)

private fun AyahKey.next() = AyahKey.of(surah, ayah + 1) ?: AyahKey.of(surah + 1, 1)

/** The tracker hears in windows of a few words, so it sees a place left or entered a little late. */
private const val REACH = 2

/** Ayahs the voice can pass while the tracker looks for it. */
private const val NEAR = 10
