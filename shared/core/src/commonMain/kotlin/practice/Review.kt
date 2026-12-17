package com.haithamassoli.aywabayan.core.practice

import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.search.SimilarPassages
import com.haithamassoli.aywabayan.core.search.comparePassages

/** Voice suggestions need explicit confirmation. Hints and repeated attempts count since last mastery. */
fun weaknessDue(
    peeks: Int,
    retries: Int,
    confirmed: Boolean,
): Boolean = confirmed || peeks >= 2 || retries >= 2

private const val QUIZ_LENGTH = 10

/** Prompts and answers stay in the selected consecutive range, even for page joins. */
fun quizOrder(
    kind: String,
    texts: List<String>,
    pages: List<Int>,
    weak: List<Int>,
): List<Int> {
    require(texts.size == pages.size)
    val indices = texts.indices
    val withNext = 0 until texts.lastIndex
    // Sample before looking up similar pairs. Even an all-Quran quiz needs only a short set,
    // and a matching pair should not be asked again in reverse order.
    return when (kind) {
        "complete" -> indices.filter { ' ' in texts[it].trim() }.shuffled().take(QUIZ_LENGTH)
        "next" -> withNext.shuffled().take(QUIZ_LENGTH)
        "random" -> indices.shuffled().take(QUIZ_LENGTH)
        "bridge" -> withNext.filter { pages[it] + 1 == pages[it + 1] }.shuffled().take(QUIZ_LENGTH)
        "similar" -> contrastingPairs(texts)
        "weak" -> weak.distinct().filter { it in indices }.shuffled()
        else -> error("Unknown quiz: $kind")
    }
}

private fun contrastingPairs(texts: List<String>): List<Int> {
    val passages = SimilarPassages(texts)
    val pairs = mutableSetOf<Pair<Int, Int>>()
    return texts.indices
        .shuffled()
        .asSequence()
        .filter { index ->
            val other = passages.partner(texts, index)
            other != null && pairs.add(minOf(index, other) to maxOf(index, other))
        }.take(QUIZ_LENGTH)
        .toList()
}

// Exact refrains have no contrasting words for this exercise.
private fun SimilarPassages.partner(
    texts: List<String>,
    index: Int,
) = matches(index).firstOrNull { !comparePassages(texts[index], texts[it]).identical }

fun quizSimilar(
    texts: List<String>,
    index: Int,
): Int = if (index in texts.indices) QuizPartners(texts).of(index) else -1

/**
 * [quizSimilar] for every prompt of one deck, with the index of [texts] built once. Building it over all 6,236
 * ayahs is most of an answer's cost, about 15 ms on a desktop JVM (docs/perf/PERFORMANCE_AUDIT.md, F7). Safe to
 * share between threads: [of] only reads the index.
 */
class QuizPartners(
    private val texts: List<String>,
) {
    private val passages = SimilarPassages(texts)

    /** The index of a contrasting ayah, or -1. */
    fun of(index: Int): Int = if (index in texts.indices) passages.partner(texts, index) ?: -1 else -1
}

data class DailyPages(
    val fresh: List<Int>,
    val near: List<Int>,
    val far: List<Int>,
)

/**
 * Page numbers before the chosen starting point are outside this plan. Recent review walks back
 * from today's lesson; older pages rotate in reading order, continuing even after the final lesson.
 */
fun dailyPages(
    start: Int,
    newCount: Int,
    nearCount: Int,
    farCount: Int,
    day: Int,
): DailyPages {
    require(Mushaf.isValidPage(start) && newCount > 0 && nearCount >= 0 && farCount >= 0 && day >= 0)
    val end = Mushaf.PAGE_COUNT + 1
    val today = (start + day.toLong() * newCount).coerceAtMost(end.toLong()).toInt()
    val recent = maxOf(start, today - nearCount)
    val older = recent - start
    // Advance against each day's pool size. Taking day * quota modulo today's growing pool
    // would repeatedly pick the first pages when the two quotas are equal.
    val lastLesson = (end - start - 1) / newCount
    var offset = 0
    for (previous in 0 until minOf(day, lastLesson + 1)) {
        val size = previous * newCount - nearCount
        offset = if (size <= farCount) 0 else (offset + farCount) % size
    }
    if (day > lastLesson + 1 && older > 0) {
        offset = ((offset + (day - lastLesson - 1).toLong() * farCount) % older).toInt()
    }
    return DailyPages(
        fresh = (today until end).take(newCount.coerceAtMost(end)),
        near = (recent until today).toList(),
        far = List(minOf(older, farCount)) { start + (offset + it) % older },
    )
}
