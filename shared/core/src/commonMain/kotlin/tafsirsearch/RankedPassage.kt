package com.haithamassoli.aywabayan.core.tafsirsearch

import kotlin.math.ln

// How passages are ranked. The weights were chosen on 100 questions written without looking at the search, and checked
// on 213 questions of QuranQA 2023 they were not chosen on (docs/tafsir-search-plan.md).

/** A passage found: [passage] in its index, [key] and [number] as they were added. */
internal class RankedPassage(
    val passage: Int,
    val key: Int,
    val number: Int,
    val score: Double,
    /** [TafsirIndex.textOf] it. */
    val text: Int,
    /** How many of the query's concepts it has a word for. */
    val concepts: Int,
)

/**
 * The passages of every index of [indexes] that have a word of [query], in no order, a list per index.
 *
 * BM25 with the counts of all the indexes together, so the scores compare across books: a word is rare when the whole
 * shelf rarely has it. Within a concept (a word asked, with what stands for it) the best of its words counts, not their
 * sum: a passage with «الغم» and «الحزن» and «الكرب» is not three times about «اكتئاب».
 */
internal fun rankPassages(
    query: TafsirQuery,
    indexes: List<TafsirIndex>,
    accepts: (key: Int) -> Boolean = { true },
): List<List<RankedPassage>> {
    val passages = indexes.sumOf { it.passageCount }
    val meanWords = indexes.sumOf { it.totalWords.toDouble() } / maxOf(passages, 1)
    val terms = HashMap<String, List<TafsirIndex.Term?>>()

    fun entriesOf(term: String): List<TafsirIndex.Term?> =
        terms.getOrPut(term) { indexes.map { index -> index.find(term) } }

    fun weightOf(entries: List<TafsirIndex.Term?>): Double {
        val having = entries.sumOf { it?.count ?: 0 }
        return ln(1 + (passages - having + SMOOTHING) / (having + SMOOTHING))
    }
    return indexes.mapIndexed { at, index ->
        val scorer = PassageScorer(index, meanWords)
        for (concept in query.concepts) {
            for (choice in concept) {
                for (stem in choice.stems) {
                    val entries = entriesOf(stem)
                    entries[at]?.let { scorer.add(it, weightOf(entries)) }
                }
                scorer.keepWithAll(choice.stems.size)
                if (choice.exact != null) {
                    // A form that is the stem's only one has no list of its own.
                    val stems = entriesOf(choice.stems.single())
                    val entries =
                        entriesOf(choice.exact).mapIndexed { i, own -> if (own?.count == 0) stems[i] else own }
                    entries[at]?.let { scorer.add(it, weightOf(entries) * EXACT_WEIGHT) }
                }
                scorer.closeChoice(choice.weight)
            }
            scorer.closeConcept()
        }
        scorer.found(accepts)
    }
}

/** The scores of one index's passages, added up choice by choice and concept by concept. */
private class PassageScorer(
    private val index: TafsirIndex,
    private val meanWords: Double,
) {
    private val total = DoubleArray(index.passageCount)
    private val concepts = IntArray(index.passageCount)
    private val concept = DoubleArray(index.passageCount)
    private val choice = DoubleArray(index.passageCount)
    private val words = IntArray(index.passageCount)
    private val inChoice = PassageSet(index.passageCount)
    private val inConcept = PassageSet(index.passageCount)
    private val inQuery = PassageSet(index.passageCount)

    fun add(
        term: TafsirIndex.Term,
        weight: Double,
    ) {
        index.forEachPassage(term) { passage, times ->
            inChoice.add(passage)
            val length = 1 - LENGTH_WEIGHT + LENGTH_WEIGHT * index.wordsOf(passage) / meanWords
            choice[passage] += weight * times * (SATURATION + 1) / (times + SATURATION * length)
            words[passage]++
        }
    }

    /** Drops from the open choice the passages without all of its [count] words: «ضيق الصدر» is no «ضيق» alone. */
    fun keepWithAll(count: Int) {
        if (count > 1) inChoice.forEach { if (words[it] < count) choice[it] = 0.0 }
    }

    fun closeChoice(weight: Double) {
        inChoice.forEach {
            if (choice[it] > 0) {
                inConcept.add(it)
                concept[it] = maxOf(concept[it], choice[it] * weight)
            }
            choice[it] = 0.0
            words[it] = 0
        }
        inChoice.clear()
    }

    fun closeConcept() {
        inConcept.forEach {
            inQuery.add(it)
            total[it] += concept[it]
            concepts[it]++
            concept[it] = 0.0
        }
        inConcept.clear()
    }

    fun found(accepts: (key: Int) -> Boolean): List<RankedPassage> =
        buildList {
            inQuery.forEach {
                val key = index.keyOf(it)
                if (accepts(key)) {
                    add(RankedPassage(it, key, index.numberOf(it), total[it], index.textOf(it), concepts[it]))
                }
            }
        }
}

/** The passages touched, so that clearing the scores costs what was found and not the size of the book. */
private class PassageSet(
    capacity: Int,
) {
    private val members = IntArray(capacity)
    private val present = BooleanArray(capacity)
    private var size = 0

    fun add(passage: Int) {
        if (present[passage]) return
        present[passage] = true
        members[size++] = passage
    }

    inline fun forEach(action: (Int) -> Unit) {
        for (i in 0 until size) action(members[i])
    }

    fun clear() {
        forEach { present[it] = false }
        size = 0
    }
}

/** BM25's k1 and b at their usual values. */
private const val SATURATION = 1.2
private const val LENGTH_WEIGHT = 0.75

/** What keeps BM25's weight of a word finite when every passage has it, or none. */
private const val SMOOTHING = 0.5

/** What the very form that was typed adds to its stem's score. */
private const val EXACT_WEIGHT = 0.3
