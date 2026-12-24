package com.haithamassoli.aywabayan.core.tafsirsearch

import com.haithamassoli.aywabayan.core.AyahKey

/** A book, or anything else that says something of an ayah, by its [id] in the app. */
class TafsirSourceIndex(
    val id: String,
    val index: TafsirIndex,
)

/** The best passage a book has on an ayah. */
class TafsirPassageHit(
    val source: String,
    val passage: Int,
)

/**
 * An ayah found, with the best passage of each book that has one, best first; none when only its topics matched, and
 * then one of the books searched has a text on it.
 *
 * @property score how well it answers, comparable within one search only.
 */
class TafsirHit(
    val ayah: AyahKey,
    val score: Double,
    val passages: List<TafsirPassageHit>,
)

class TafsirResults(
    val query: TafsirQuery,
    val topics: List<QuranTopic>,
    val hits: List<TafsirHit>,
)

/**
 * The search inside the tafsirs: ayahs whose tafsirs speak of what was asked. It answers with places in the books,
 * in their own words, and never with an answer of its own.
 */
class TafsirTextSearch(
    private val dictionary: SearchDictionary,
    private val topics: QuranTopics,
    private val topicsIndex: TafsirIndex,
) {
    /**
     * Searches [sources].
     *
     * @param surah only ayahs of this surah, when given.
     * @param widened whether the words of the dictionary count too; false when the reader wants their own words only.
     */
    fun search(
        text: String,
        sources: List<TafsirSourceIndex>,
        surah: Int? = null,
        widened: Boolean = true,
        limit: Int = MAX_HITS,
    ): TafsirResults {
        val indexes = sources.map { it.index } + topicsIndex
        val query = QueryReader(text, indexes).read(dictionary.takeIf { widened })
        if (query.concepts.isEmpty()) return TafsirResults(query, emptyList(), emptyList())
        val ranked = rankPassages(query, indexes) { surah == null || it / KEY_BASE == surah }
        val found = HashMap<Int, MutableList<Pair<String?, RankedPassage>>>()
        ranked.forEachIndexed { at, passages ->
            val best = HashMap<Int, RankedPassage>()
            for (passage in passages) {
                val known = best[passage.key]
                if (known == null || passage.score > known.score) best[passage.key] = passage
            }
            for ((key, passage) in best) found.getOrPut(key) { mutableListOf() } += sources.getOrNull(at)?.id to passage
        }
        val ordered =
            found
                .map { (key, passages) -> Candidate(key, passages.sortedByDescending { it.second.score }) }
                .filter { it.signature.isNotEmpty() || sources.any { source -> source.index.has(it.key) } }
                .sortedWith(compareByDescending<Candidate> { it.score }.thenBy { it.key })
        val hits =
            ordered.withoutRepeats().take(limit).map { candidate ->
                TafsirHit(
                    ayah = AyahKey(candidate.key / KEY_BASE, candidate.key % KEY_BASE),
                    score = candidate.score,
                    passages =
                        candidate.passages.mapNotNull { (id, passage) ->
                            id?.let { TafsirPassageHit(it, passage.number) }
                        },
                )
            }
        return TafsirResults(query, if (surah == null) topics.search(query, MAX_TOPICS) else emptyList(), hits)
    }

    /** An ayah and what was found on it. Books that agree on it raise it, each less than the one before. */
    private class Candidate(
        val key: Int,
        val passages: List<Pair<String?, RankedPassage>>,
    ) {
        val score: Double = passages.foldRight(0.0) { (_, passage), rest -> passage.score + rest * AGREEMENT }

        /** The books' passages by number and text: equal for ayahs that share one entry. */
        val signature: List<Triple<String, Int, Int>> =
            passages.mapNotNull { (id, passage) -> id?.let { Triple(it, passage.number, passage.text) } }
    }

    /** A book that explains several ayahs at once has its text on each: only the best placed of a run is kept. */
    private fun List<Candidate>.withoutRepeats(): List<Candidate> {
        val kept = HashMap<Int, Candidate>()
        return filter { candidate ->
            val repeats =
                candidate.signature.isNotEmpty() &&
                    listOf(candidate.key - 1, candidate.key + 1).any { kept[it]?.signature == candidate.signature }
            kept[candidate.key] = candidate
            !repeats
        }
    }

    private companion object {
        const val MAX_HITS = 200
        const val MAX_TOPICS = 20

        /** What the next book's agreement counts beside the one before it. */
        const val AGREEMENT = 0.5
    }
}
