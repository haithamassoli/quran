package com.haithamassoli.aywabayan.core.hifz

import kotlinx.serialization.Serializable
import kotlin.math.ceil

/**
 * What the microphone made of an answer recited from memory. It only proposes: it can mishear, so the reader confirms
 * it or says otherwise before it counts.
 *
 * Words are their places in the answer, from 0, over all of its ayahs.
 */
@Serializable
data class HifzHeard(
    /** `null` when too little was heard to say anything, which is never held against the reader. */
    val grade: HifzStrength?,
    /** The words left out, changed or told to the reader, in order. */
    val faults: List<Int> = emptyList(),
    /** The words asked for that were neither heard nor found wrong, in order. */
    val unheard: List<Int> = emptyList(),
    /** An examiner's counts: the slips the reader put right, and the times the words had to be given. */
    val prompts: Int = 0,
    val openings: Int = 0,
    /** The ayahs to go over again if this was no good answer: where the words went wrong and where they ended. */
    val ayahs: List<Int> = emptyList(),
)

/**
 * How an answer went whose ayahs have so many [words] each, when [read] of them were heard, something was [left] out from
 * these on, [changed] were said as another word and [told] were given to the reader. The first [given] stood on the
 * screen already, so nothing is made of them. Faults side by side are one slip: a phrase left out is forgotten once.
 * [lines] is how much was asked for, which can end within a long ayah of the answer.
 */
fun HifzQuestion.heard(
    words: List<Int>,
    given: Int,
    read: Set<Int>,
    left: Set<Int>,
    lines: Int,
    changed: Set<Int> = emptySet(),
    told: Set<Int> = emptySet(),
): HifzHeard {
    val size = words.sum()
    val answer = given until size
    val asked = askedWords(size, given, lines)
    if (answer.count { it in read } < minOf(FEWEST_WORDS, asked.count())) return HifzHeard(null)
    // From the whole answer: a reader who went on past what was asked can slip there too.
    // A gap can begin in the words on the screen and go on past them.
    val slipped = (left + told).flatMapTo(changed.toMutableSet()) { it..gapEnd(it, read, size) }
    val wrong = answer.filter { it in slipped }
    val unheard = asked.filter { it !in read && it !in wrong }
    val reached = asked.count() - unheard.size
    val whole = reached >= asked.count() * WHOLE
    val slips = wrong.runs()
    // A stretch with a word given in it was one opening, however it began.
    val openings = slips.count { run -> run.any { it in told } }
    val grade =
        when {
            // An exam would take off no more than a slip for all that was left out or never reached.
            asked.count { it in read } < asked.count() * HALF -> HifzStrength.LOST

            slips.size > FEW_SLIPS -> HifzStrength.WEAK

            slips.isEmpty() && whole -> HifzStrength.STRONG

            else -> HifzStrength.FAIR
        }
    val opened = answer.filter { it in told }
    val ends = words.runningReduce { sum, count -> sum + count }
    // An examiner thinks more of a word they had to give than of one put right.
    val stumbles = opened.ifEmpty { wrong } + listOfNotNull(unheard.stoppedAt(read).takeIf { !whole })
    return HifzHeard(
        grade,
        wrong,
        unheard,
        prompts = slips.size - openings,
        // A reader who stops short would have had to be given the rest.
        openings = openings + if (whole) 0 else 1,
        ayahs = stumbles.map { place -> first + ends.indexOfFirst { place < it } }.distinct().sorted(),
    )
}

/** The words to recite, of an answer of [words] whose first [given] stand in the question: [lines] can end within an ayah. */
fun HifzQuestion.askedWords(
    words: Int,
    given: Int,
    lines: Int,
): IntRange = given until due(words, lines).coerceAtLeast(minOf(given + 1, words))

/**
 * Whether a reader of whose answer [read] was heard has come to the end of what was asked, so that a silence now is the
 * end and not a pause to think. The last word alone does not say so: the tracker can jump there from the middle. One word
 * is let go of in any answer, or a slip in a short one would leave its reader waiting.
 */
fun HifzQuestion.recitedThrough(
    words: Int,
    given: Int,
    read: Set<Int>,
    lines: Int,
): Boolean {
    val asked = askedWords(words, given, lines)
    val said = asked.count { it in read }
    return !asked.isEmpty() && asked.last in read && (said >= asked.count() - 1 || said >= asked.count() * WHOLE)
}

/**
 * The last word of the gap that begins at [start], or [start] itself. The engine names only the first word of a phrase
 * left out; the rest of it, up to where the voice went on, was only not heard. After the last word heard there is no gap:
 * the reader stopped.
 */
private fun gapEnd(
    start: Int,
    read: Set<Int>,
    size: Int,
): Int = (start + 1 until size).firstOrNull { it in read }?.let { it - 1 } ?: start

/** Where the reader stopped, of what was not heard: after the last word that was, as one before it can be a miss. */
private fun List<Int>.stoppedAt(read: Set<Int>): Int? {
    val last = read.maxOrNull() ?: return firstOrNull()
    return firstOrNull { it > last } ?: firstOrNull()
}

/** The stretches of neighbouring places. */
private fun List<Int>.runs(): List<List<Int>> =
    fold(mutableListOf<MutableList<Int>>()) { runs, place ->
        if (runs.lastOrNull()?.last() == place - 1) runs.last() += place else runs += mutableListOf(place)
        runs
    }

/** How many of the answer's [words] fill the [lines] asked for. A question about an ayah asks for all of it. */
private fun HifzQuestion.due(
    words: Int,
    lines: Int,
): Int {
    if (kind != HifzQuestionKind.CONTINUE) return words
    val filled = (first..last).sumOf { index -> ayahAt(index).let { MushafUnits.ofAyah(it).lines(it.ayah, it.ayah) } }
    return if (filled <= lines) words else ceil(words.toDouble() * lines / filled).toInt()
}

/** One word can be a noise taken for speech. */
private const val FEWEST_WORDS = 2
private const val HALF = 0.5

/** The tracker can miss the last words, or one in the middle, of what was recited well. */
private const val WHOLE = 0.8

/** «خطأ أو اثنان». */
private const val FEW_SLIPS = 2
