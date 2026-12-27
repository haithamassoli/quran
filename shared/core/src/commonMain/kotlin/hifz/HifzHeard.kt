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
)

/**
 * How an answer of [words] words went when [read] of them were heard, [faults] were left out or changed and [told] were
 * given to the reader. The first [given] stood on the screen already, so nothing is made of them. Faults side by side
 * are one slip: a phrase left out is forgotten once. [lines] is how much was asked for, which can end within a long
 * ayah of the answer.
 */
fun HifzQuestion.heard(
    words: Int,
    given: Int,
    read: Set<Int>,
    faults: Set<Int>,
    lines: Int,
    told: Set<Int> = emptySet(),
): HifzHeard {
    val answer = given until words
    val asked = given until due(words, lines).coerceAtLeast(minOf(given + 1, words))
    if (answer.count { it in read } < minOf(FEWEST_WORDS, asked.count())) return HifzHeard(null)
    // From the whole answer: a reader who went on past what was asked can slip there too.
    val wrong = answer.filter { it in faults || it in told }
    val unheard = asked.filter { it !in read && it !in wrong }
    val reached = asked.count() - unheard.size
    val whole = reached >= asked.count() * WHOLE
    val slips = wrong.runs()
    val grade =
        when {
            reached < asked.count() * HALF || slips > FEW_SLIPS -> HifzStrength.WEAK
            slips == 0 && whole -> HifzStrength.STRONG
            else -> HifzStrength.FAIR
        }
    return HifzHeard(
        grade,
        wrong,
        unheard,
        prompts = wrong.filter { it !in told }.runs(),
        // A reader who stops short would have had to be given the rest.
        openings = answer.filter { it in told }.runs() + if (whole) 0 else 1,
    )
}

/** How many stretches of neighbouring places there are. */
private fun List<Int>.runs(): Int = count { it - 1 !in this }

/** How many of the answer's [words] fill the [lines] asked for. A question about an ayah asks for all of it. */
private fun HifzQuestion.due(
    words: Int,
    lines: Int,
): Int {
    if (kind != HifzQuestionKind.CONTINUE && kind != HifzQuestionKind.FIRST) return words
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
