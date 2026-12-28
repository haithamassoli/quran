package com.haithamassoli.aywabayan.core.search

import com.haithamassoli.aywabayan.core.text.ArabicNormalizer

/**
 * Lexical suggestions, not a scholarly classification. Indices refer to the caller's mushaf order.
 * Index consecutive word pairs so a page can find related phrases without comparing every pair of ayahs.
 * A lone shared word (or a common short ending on two long ayahs) is not enough.
 */
class SimilarPassages(
    texts: List<String>,
) {
    private val verses = texts.map { ArabicNormalizer.normalize(it).split(' ') }
    private val positions = mutableMapOf<String, MutableList<Int>>()

    init {
        verses.forEachIndexed { index, words ->
            words.phrases().distinct().forEach { positions.getOrPut(it) { mutableListOf() }.add(index) }
        }
    }

    fun matches(index: Int): List<Int> {
        val source = verses[index]
        val candidates = source.phrases().flatMap { positions[it].orEmpty() }.toSet() - index
        return candidates
            .mapNotNull { other -> score(source, verses[other])?.let { other to it } }
            .sortedWith(compareByDescending<Pair<Int, Double>> { it.second }.thenBy { it.first })
            .map { it.first }
    }

    private fun List<String>.phrases() = if (size == 1) this else zipWithNext { a, b -> "$a $b" }

    // Weigh both a long common run and overall overlap. Count repeated words only as often as they occur.
    private fun score(
        a: List<String>,
        b: List<String>,
    ): Double? {
        if (a == b) return Double.MAX_VALUE
        val counts = a.groupingBy { it }.eachCount().toMutableMap()
        val shared =
            b.count { word ->
                val remaining = counts[word] ?: 0
                if (remaining > 0) counts[word] = remaining - 1
                remaining > 0
            }
        val coverage = shared.toDouble() / minOf(a.size, b.size)
        val run = longestRun(a, b)
        val short = maxOf(a.size, b.size) <= SHORT_LENGTH && shared >= 2
        val close = shared >= MIN_SHARED && coverage >= MIN_COVERAGE
        // Prefer a close parallel over a short quotation embedded in a much longer ayah.
        val rank = (run + shared).toDouble() / (a.size + b.size) + run.toDouble() / (run + LONG_RUN)
        return rank.takeIf { short || close || run >= LONG_RUN }
    }

    private fun longestRun(
        a: List<String>,
        b: List<String>,
    ): Int {
        val runs = IntArray(b.size + 1)
        var longest = 0
        for (word in a) {
            for (j in b.indices.reversed()) {
                runs[j + 1] = if (word == b[j]) runs[j] + 1 else 0
                longest = maxOf(longest, runs[j + 1])
            }
        }
        return longest
    }

    private companion object {
        const val SHORT_LENGTH = 4
        const val LONG_RUN = 5
        const val MIN_SHARED = 3
        const val MIN_COVERAGE = 0.6
    }
}

/** The exact pack spelling, including vowels. What the words around a word change in it is not a difference. */
data class ComparedWord(
    val text: String,
    val different: Boolean,
)

data class PassageComparison(
    val first: List<ComparedWord>,
    val second: List<ComparedWord>,
) {
    val identical: Boolean = (first + second).none { it.different }
}

/** Pause, quarter and prostration signs, the sukun, the madd and the small letters of a lengthened vowel. */
private val signs = Regex("[\u06D6-\u06ED\u0652\u0653\u00A0]")

/** Each tanween has a form for the letter after it, and one with a small meem before a baa. */
private val tanween =
    listOf(
        "\u064B" to Regex("\u0657|\u064E\u06E2"),
        "\u064C" to Regex("\u065E|\u064F\u06E2"),
        "\u064D" to Regex("\u0656|\u0650\u06ED"),
    )

/** The shadda that the end of the word before puts on the first letter. */
private val idgham = Regex("^(.[\u064E-\u0650]?)\u0651")

/** What two readings of [word] are compared by; tools/quran-data/similar.py has the same rule. */
internal fun spelling(word: String): String {
    val plain = tanween.fold(word) { text, (sign, forms) -> text.replace(forms, sign) }.replace(signs, "").trim()
    return plain.replace(idgham, "$1")
}

/** With a space on both sides, so that one is only found in another as whole words; a mark of its own is no word. */
internal fun List<String>.spelled() = map(::spelling).filter { it.isNotEmpty() }.joinToString(" ", " ", " ")

/** Whether the two are the same to a reader, whatever pause or hizb mark one of them has. */
fun readsLike(
    first: String,
    second: String,
): Boolean = first == second || first.split(' ').spelled() == second.split(' ').spelled()

/** Most are told apart by their letters alone, which spares spelling out the whole Quran. */
private fun letters(text: String) = text.filter { it in '\u0621'..'\u064A' && it != '\u0640' }

/** Whether another of [texts] than the one at [index] begins with the words [shown] of it, read as [readsLike] does. */
fun alsoBegins(
    index: Int,
    shown: String,
    texts: List<String>,
): Boolean {
    val own = letters(shown)
    val words = shown.split(' ').spelled()
    return texts.indices.any {
        it != index && letters(texts[it]).startsWith(own) && texts[it].split(' ').spelled().startsWith(words)
    }
}

/** Every other place of [texts] that [readsLike] the one at [index]. */
fun repeatsOf(
    index: Int,
    texts: List<String>,
): List<Int> {
    val own = letters(texts[index])
    return texts.indices.filter { it != index && letters(texts[it]) == own && readsLike(texts[it], texts[index]) }
}

/** Align the longest common subsequence so an insertion does not shift every subsequent highlight. */
fun comparePassages(
    first: String,
    second: String,
): PassageComparison {
    val left = first.split(' ')
    val right = second.split(' ')
    val a = left.map(::spelling)
    val b = right.map(::spelling)
    val lengths = Array(a.size + 1) { IntArray(b.size + 1) }
    for (i in a.indices.reversed()) {
        for (j in b.indices.reversed()) {
            lengths[i][j] = if (a[i] == b[j]) 1 + lengths[i + 1][j + 1] else maxOf(lengths[i + 1][j], lengths[i][j + 1])
        }
    }
    val aligned = mutableMapOf<Int, Int>()
    var i = 0
    var j = 0
    while (i < a.size && j < b.size) {
        when {
            a[i] == b[j] -> aligned[i++] = j++
            lengths[i + 1][j] >= lengths[i][j + 1] -> i++
            else -> j++
        }
    }
    // A phrase moved across a common block. Highlight both halves of the reversal.
    val stable = stableWords(aligned, a, b)
    return PassageComparison(
        left.mapIndexed { k, text -> ComparedWord(text, k !in stable) },
        right.mapIndexed { k, text -> ComparedWord(text, k !in stable.values) },
    )
}

private fun stableWords(
    aligned: Map<Int, Int>,
    a: List<String>,
    b: List<String>,
): Map<Int, Int> {
    val unmatched = b.indices.minus(aligned.values.toSet()).groupBy { b[it] }
    val moved =
        a.indices.filterNot(aligned::containsKey).flatMap { u ->
            unmatched[a[u]].orEmpty().map { v -> u to v }
        }
    return aligned.filter { (x, y) -> moved.none { (u, v) -> (u < x) != (v < y) } }
}
