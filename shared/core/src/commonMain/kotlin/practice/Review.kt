package com.haithamassoli.aywabayan.core.practice

import com.haithamassoli.aywabayan.core.search.SimilarPassages
import com.haithamassoli.aywabayan.core.search.comparePassages

/** Voice suggestions need explicit confirmation. Hints and repeated attempts count since last mastery. */
fun weaknessDue(
    peeks: Int,
    retries: Int,
    confirmed: Boolean,
): Boolean = confirmed || peeks >= 2 || retries >= 2

/**
 * The ayah to set beside another in a question, by their wording. For every question of one deck, with the index of
 * [texts] built once: building it over all 6,236 ayahs is most of an answer's cost, about 15 ms on a desktop JVM. Safe
 * to share between threads: [of] only reads the index.
 */
class QuizPartners(
    private val texts: List<String>,
) {
    private val passages = SimilarPassages(texts)

    /** The index of a contrasting ayah, or `null`: exact refrains have no contrasting words for this exercise. */
    fun of(index: Int): Int? =
        passages.matches(index).firstOrNull { !comparePassages(texts[index], texts[it]).identical }
}
