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

/** The exact pack spelling, including vowels. Pause and quarter marks alone are not differences. */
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

private val pauseMarks = Regex("[ۖ-۞۩]")

/** Align the longest common subsequence so an insertion does not shift every subsequent highlight. */
fun comparePassages(
    first: String,
    second: String,
): PassageComparison {
    val left = first.split(' ')
    val right = second.split(' ')
    val a = left.map { it.replace(pauseMarks, "").trim() }
    val b = right.map { it.replace(pauseMarks, "").trim() }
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
