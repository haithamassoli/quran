package com.haithamassoli.aywabayan.core.search

import com.haithamassoli.aywabayan.core.text.ArabicNormalizer
import com.haithamassoli.aywabayan.core.text.withAsciiDigits

/**
 * One result the search can give, in the words the reader sees: its [title], the [section] it is found in, its
 * [summary] and the names of its [options] («داكن» of «المظهر»). [keywords] are matched but never shown.
 */
class NamedEntry<T>(
    val target: T,
    val title: String,
    val section: String = "",
    val summary: String = "",
    val options: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
)

/** A result, and the [option] of it that the query named, for the result to say why it is there. */
data class NamedMatch<T>(
    val target: T,
    val option: String? = null,
)

/**
 * Finds the things of a list the way a reader names them: the settings, the tafsirs.
 *
 * - Every word of the query must match the same entry, in any order. The [fillers], words that only phrase the
 *   question («كيف أغيّر», «تفسير»), are left out unless there is nothing else.
 * - Spelling is folded ([ArabicNormalizer], the hamza on waw and yeh, Arabic digits), and the article with what
 *   attaches to it (`ال`, `وال`, `بال`, `لل`) does not count.
 * - The beginning of a word is enough, so results show while the reader types.
 * - Only when nothing matches, one slip in one word of four letters or more is forgiven: «المضهر» finds «المظهر».
 *
 * A match in the title counts most, then in an option, a keyword, the section and the summary. Entries that match
 * equally keep the order they were given in, that of the screen. An entry is not a result for the name of its section
 * alone: the section is one itself, and would otherwise come with all its rows.
 */
class NamedSearch<T>(
    entries: List<NamedEntry<T>>,
    fillers: List<String> = emptyList(),
) {
    private val entries = entries.map(::IndexedEntry)
    private val fillers = fillers.flatMap(::searchWords).toSet()

    /** The best match first; empty for a query without a letter or digit. */
    fun find(query: String): List<NamedMatch<T>> {
        val typed = wordsOf(query)
        val meant = typed.filterNot { it.bare in fillers }.ifEmpty { typed }.distinctBy { it.bare }
        if (meant.isEmpty()) return emptyList()
        return rank(meant, typos = 0, typed).ifEmpty { rank(meant, typos = 1, typed) }
    }

    private fun rank(
        query: List<Word>,
        typos: Int,
        typed: List<Word>,
    ): List<NamedMatch<T>> =
        entries
            .mapNotNull { entry ->
                entry.match(query, typos)?.let { (score, match) ->
                    score + maxOf(entry.bonus(query), entry.bonus(typed)) to match
                }
            }.sortedByDescending { it.first }
            .map { it.second }

    private class IndexedEntry<T>(
        private val entry: NamedEntry<T>,
    ) {
        private val fields =
            buildList {
                add(Field(entry.title, TITLE))
                entry.options.forEach { add(Field(it, OPTION, it)) }
                entry.keywords.forEach { add(Field(it, KEYWORD)) }
                add(Field(entry.section, SECTION))
                add(Field(entry.summary, SUMMARY))
            }

        fun match(
            query: List<Word>,
            typos: Int,
        ): Pair<Int, NamedMatch<T>>? {
            val hits =
                query.mapNotNull { word ->
                    fields.mapNotNull { it.hit(word, typos > 0) }.maxByOrNull { it.score }
                }
            val found =
                hits.size == query.size && hits.count { it.typo } <= typos && hits.any { it.field.weight != SECTION }
            val option = hits.firstNotNullOfOrNull { it.field.option }
            return if (found) hits.sumOf { it.score } to NamedMatch(entry.target, option) else null
        }

        /** The whole name of a setting or of an option, typed out, comes before everything that contains it. */
        fun bonus(query: List<Word>): Int {
            val name = query.map { it.bare }
            return fields.maxOf { field ->
                when {
                    field.words.map { it.bare } != name -> 0
                    field.weight == TITLE -> WHOLE_TITLE
                    field.weight == OPTION -> WHOLE_OPTION
                    else -> 0
                }
            }
        }
    }

    private class Hit(
        val field: Field,
        val score: Int,
        val typo: Boolean,
    )

    private class Field(
        text: String,
        val weight: Int,
        val option: String? = null,
    ) {
        val words: List<Word> = wordsOf(text)

        fun hit(
            query: Word,
            typos: Boolean,
        ): Hit? {
            // A slip against running text would match by accident: only names and keywords are compared that loosely.
            val loose = typos && weight >= KEYWORD
            val loss = words.mapNotNull { query.distance(it, loose) }.minOrNull() ?: return null
            // «المظهر» before «المظهر والألوان», also for a query that spells neither.
            val longer = if (weight == TITLE) minOf(words.size - 1, LONGEST_NAME) else 0
            return Hit(this, weight - loss - longer, typo = loss == TYPO)
        }
    }

    private companion object {
        const val TITLE = 100
        const val OPTION = 90
        const val KEYWORD = 80
        const val SECTION = 45
        const val SUMMARY = 40

        /** The most a long name loses to a short one: never what tells a prefix from a whole word. */
        const val LONGEST_NAME = 4
        const val WHOLE_TITLE = 100
        const val WHOLE_OPTION = 50
    }
}

/** A folded word, and the same without its article. */
private class Word(
    val text: String,
) {
    val bare: String =
        ARTICLES.firstOrNull { text.startsWith(it) && text.length - it.length >= MIN_STEM }?.let(text::removePrefix)
            ?: text

    /** What a match of this typed word with [other] costs, or `null` when they do not match. */
    fun distance(
        other: Word,
        typos: Boolean,
    ): Int? =
        when {
            text == other.text -> 0
            bare == other.bare -> ARTICLE
            other.text.startsWith(text) || other.bare.startsWith(bare) -> PREFIX
            particleOf(other) -> PARTICLE
            bare.length >= MIN_LOOSE && bare in other.bare -> INSIDE
            typos && isSlipOf(other) -> TYPO
            else -> null
        }

    /** «بصوت» for «صوت». Only when the rest is the whole word: «وضع» and «لون» begin with a letter of their own. */
    private fun particleOf(other: Word): Boolean =
        text.length > MIN_STEM && text.first() in PARTICLES && text.drop(1) == other.bare

    private fun isSlipOf(other: Word): Boolean =
        minOf(bare.length, other.bare.length) >= MIN_LOOSE &&
            bare.none { it.isDigit() } &&
            isOneSlipAway(bare, other.bare)

    private companion object {
        const val ARTICLE = 5
        const val PREFIX = 10
        const val PARTICLE = 15
        const val INSIDE = 20
    }
}

private const val TYPO = 35

/** The shortest word an article or a particle leaves behind. */
private const val MIN_STEM = 3

/** The shortest word that may match inside another one, or with a slip. */
private const val MIN_LOOSE = 4

/** The article with what attaches to it, the longest first. */
private val ARTICLES = listOf("وبال", "فبال", "وال", "فال", "بال", "كال", "ولل", "لل", "ال")
private const val PARTICLES = "وفبلك"

private val NOT_WORD = Regex("[^\\u0621-\\u064Aa-z0-9]+")

/** The words of [text] as the search compares them: folded, without their article. */
internal fun searchWords(text: String): List<String> = wordsOf(text).map { it.bare }

private fun wordsOf(text: String): List<Word> =
    ArabicNormalizer
        .normalize(text)
        .withAsciiDigits()
        .lowercase()
        .replace('ؤ', 'و')
        .replace('ئ', 'ي')
        .split(NOT_WORD)
        .filter { it.isNotEmpty() }
        .map(::Word)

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
