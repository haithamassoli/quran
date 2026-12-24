package com.haithamassoli.aywabayan.core.tafsirsearch

import com.haithamassoli.aywabayan.core.text.ArabicNormalizer

/** One way to say a concept of the query: every one of [stems] in one passage, preferably as [exact]. */
internal class TermChoice(
    val stems: List<String>,
    val exact: String?,
    val weight: Double,
)

/** A word of the query and what the tafsirs say for it, for «بحثنا أيضًا عن». */
class QueryExpansion(
    val asked: String,
    val said: List<String>,
)

/**
 * A query as the search understood it: a list of concepts, each a list of [TermChoice]s any of which will do.
 *
 * @property expansions the words of the dictionary it was widened with.
 * @property repaired the stem searched in place of a word no book has, by the stem as typed.
 */
class TafsirQuery internal constructor(
    internal val concepts: List<List<TermChoice>>,
    val expansions: List<QueryExpansion>,
    internal val repaired: Map<String, String>,
) {
    private val choices = concepts.flatten()

    /** The indexes of the [words] of a passage that were looked for. */
    internal fun matchesIn(words: List<SearchWord>): List<Int> {
        val present = words.mapTo(HashSet()) { it.stem }
        val wanted = choices.filter { present.containsAll(it.stems) }.flatMapTo(HashSet()) { it.stems }
        return words.indices.filter { words[it].stem in wanted }
    }
}

/** Reads the query [text] against the words the books of [indexes] have. */
internal class QueryReader(
    private val text: String,
    private val indexes: List<TafsirIndex>,
) {
    private val words = meaningfulWords(text)
    private val concepts = words.map { mutableListOf(TermChoice(listOf(it.stem), EXACT + it.base, 1.0)) }
    private val expansions = mutableListOf<QueryExpansion>()
    private val repaired = HashMap<String, String>()

    /** The words the dictionary knows: spelt right, however rare in the books. */
    private val known = BooleanArray(words.size)

    /** @param dictionary what to widen the query with; `null` for the reader's own words only. */
    fun read(dictionary: SearchDictionary?): TafsirQuery {
        words.forEachIndexed { i, word -> otherReading(word)?.let { concepts[i] += it } }
        val keys = words.map { SearchDictionary.keyOf(text.substring(it.start, it.end)) }
        var at = 0
        while (dictionary != null && at < words.size) {
            val match = dictionary.longestMatch(keys, at)
            if (match != null) widen(at, match.first, match.second)
            at += match?.first ?: 1
        }
        // To a reader who wants their own words, only one that no book has is repaired, and that is said.
        val rare = if (dictionary == null) 1 else RARE
        // Each looks through every word of the books, and a public server answers whole paragraphs too.
        words.indices
            .filter { !known[it] && words[it].stem.length >= MIN_REPAIRED }
            .take(MAX_REPAIRED_WORDS)
            .forEach { repair(it, rare) }
        return TafsirQuery(concepts, expansions, repaired)
    }

    /** «ألوان» for «الوان», when the books have it. */
    private fun otherReading(word: SearchWord): TermChoice? =
        word
            .withoutAnArticle(text)
            ?.takeIf { other -> other.stem != word.stem && indexes.any { it.find(EXACT + other.base) != null } }
            ?.let { TermChoice(listOf(it.stem), EXACT + it.base, OTHER_READING_WEIGHT) }

    /** Adds what [entry] says for the [count] words from [at]: one more way to say the first of them. */
    private fun widen(
        at: Int,
        count: Int,
        entry: SearchDictionary.Entry,
    ) {
        known.fill(true, at, at + count)
        for (said in entry.said) {
            val stems = meaningfulWords(said).map { it.stem }.distinct()
            if (stems.isNotEmpty()) concepts[at] += TermChoice(stems, null, SAID_WEIGHT)
        }
        if (!entry.shown) return
        // A word no book has, by its own letters: what shares its stem is another word («بيرة» and «البئر»).
        val own = concepts[at].first()
        if (count == 1 && indexes.none { it.find(EXACT + words[at].base) != null }) concepts[at] -= own
        // A word of «فوائد البنوك» is a part of what was asked: «الفوائد» of a story must not come before «الربا».
        if (count > 1) {
            val phrase = words.subList(at, at + count)
            phrase.forEachIndexed { i, word ->
                concepts[at + i][0] = TermChoice(listOf(word.stem), EXACT + word.base, PART_WEIGHT)
            }
            concepts[at] += TermChoice(phrase.map { it.stem }.distinct(), null, 1.0)
        }
        val asked = text.substring(words[at].start, words[at + count - 1].end)
        // «بر الوالدين» is among what the books say for it too, and the reader knows they searched that.
        val also = entry.said.filter { ArabicNormalizer.normalize(it) != ArabicNormalizer.normalize(asked) }
        if (also.isNotEmpty()) expansions += QueryExpansion(asked, also)
    }

    /** Searches the stems one slip away from word [at] too, when hardly a passage has it. */
    private fun repair(
        at: Int,
        rare: Int,
    ) {
        val stem = words[at].stem
        val count = indexes.sumOf { it.find(stem)?.count ?: 0 }
        if (count >= rare) return
        val near = nearestStems(stem)
        val commonest = near.firstOrNull() ?: return
        // The rarer a stem, the less likely it was meant; unweighted, its rarity would put it before the commonest.
        for ((other, passages) in near) {
            concepts[at] += TermChoice(listOf(other), null, passages.toDouble() / commonest.value)
        }
        if (count == 0) repaired[stem] = commonest.key
    }

    /** The commonest stems one slip of the keyboard away from [stem], with the passages that have them. */
    private fun nearestStems(stem: String): List<Map.Entry<String, Int>> {
        val counts = HashMap<String, Int>()
        for (index in indexes) {
            index.forEachStem { other, count ->
                if (isOneSlipAway(stem, other)) counts[other] = (counts[other] ?: 0) + count
            }
        }
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(MAX_REPAIRS)
    }

    private companion object {
        /** What a word of the dictionary counts beside the word itself. */
        const val SAID_WEIGHT = 0.7

        /** What the less likely reading of a word counts beside the other. */
        const val OTHER_READING_WEIGHT = 0.5

        /** What a word counts of a phrase the dictionary has whole. */
        const val PART_WEIGHT = 0.5

        /** A word in fewer passages than this may be a slip. */
        const val RARE = 3
        const val MIN_REPAIRED = 3
        const val MAX_REPAIRS = 3
        const val MAX_REPAIRED_WORDS = 5
    }
}

/** Whether [a] becomes [b] with one letter added, dropped, changed, or swapped with its neighbour. */
internal fun isOneSlipAway(
    a: String,
    b: String,
): Boolean {
    val (short, long) = if (a.length <= b.length) a to b else b to a
    val same = short.commonPrefixWith(long).length

    // Whether the two read the same from these places on.
    fun restMatches(
        inShort: Int,
        inLong: Int,
    ) = short.substring(minOf(inShort, short.length)) == long.substring(minOf(inLong, long.length))
    return when (long.length - short.length) {
        0 -> {
            val swapped =
                same + 1 < short.length && short[same] == long[same + 1] && short[same + 1] == long[same]
            a != b && (restMatches(same + 1, same + 1) || (swapped && restMatches(same + 2, same + 2)))
        }

        1 -> {
            restMatches(same, same + 1)
        }

        else -> {
            false
        }
    }
}

/**
 * [text] with the words no book has as the books write them, for «هل تقصد؟», or `null` when nothing was repaired. The
 * spelling comes from the [snippets] shown, as an index has stems and no words.
 */
fun suggestedQuery(
    text: String,
    query: TafsirQuery,
    snippets: List<TafsirSnippet>,
): String? {
    val slips = searchWords(text).filter { it.stem in query.repaired }
    val spellings =
        slips.mapNotNull { slip -> snippets.firstNotNullOfOrNull { it.spellingOf(query.repaired.getValue(slip.stem)) } }
    if (slips.isEmpty() || spellings.size < slips.size) return null
    return buildString {
        var from = 0
        for ((slip, spelling) in slips.zip(spellings)) {
            append(text, from, slip.start).append(spelling)
            from = slip.end
        }
        append(text, from, text.length)
    }
}

/** How [this] snippet writes the word of [stem], without its tashkeel. */
private fun TafsirSnippet.spellingOf(stem: String): String? =
    searchWords(text)
        .firstOrNull { it.stem == stem }
        ?.let { text.substring(it.start, it.end).filterNot(ArabicNormalizer::isMark) }
