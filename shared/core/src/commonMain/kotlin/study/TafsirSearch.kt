package com.haithamassoli.aywabayan.core.study

import com.haithamassoli.aywabayan.core.search.NamedEntry
import com.haithamassoli.aywabayan.core.search.NamedSearch
import com.haithamassoli.aywabayan.core.search.searchWords

/** A tafsir as a list shows it: its id ([TafsirShelves]), its name and the line under it that names its author. */
class NamedTafsir(
    val source: String,
    val name: String,
    val author: String,
)

/**
 * Finds a tafsir by what a reader remembers of it: its name or its formal title, its author, its category or what it
 * is known for («بلاغة»، «أحكام»), or the century of its author («القرن الثامن»). [NamedSearch] says how words match;
 * here the name counts most, then its other names and the author, then the topics. Books that match equally keep the
 * order of [TafsirShelves].
 */
class TafsirSearch(
    books: List<NamedTafsir>,
) {
    private val search =
        NamedSearch(TafsirShelves.sorted(books) { it.source }.map { it.entry() }, FILLERS)

    /** The ids of the tafsirs that match, the best first; empty for a query without a letter or digit. */
    fun find(query: String): List<String> {
        val found = search.find(query.withPlainNames()).map { it.target }
        // «الرابع عشر» holds the word «الرابع» too, so a century that is named is checked against the author's.
        val century = centuryIn(query) ?: return found
        return found.filter { century in TafsirShelves.find(it)?.centuries.orEmpty() }
    }

    private fun NamedTafsir.entry(): NamedEntry<String> {
        val book = TafsirShelves.find(source)
        return NamedEntry(
            target = source,
            title = name.withPlainNames(),
            summary = "${TafsirShelves.categoryOf(source).topics} ${book?.topics.orEmpty()}",
            // Options, so that an author typed whole comes before the books that only share words with the name.
            options = book?.names.orEmpty().map { it.withPlainNames() },
            keywords = listOf(author.withPlainNames()) + book?.centuries.orEmpty().map(::centuryName),
        )
    }

    private companion object {
        /** Words that say a tafsir is meant, or that a name is typed with or without. */
        val FILLERS =
            listOf("تفسير", "تفاسير", "كتاب", "كتب", "الإمام", "الشيخ", "العلامة", "بن", "في", "من", "عن", "على", "al")
    }
}

/**
 * «أبو» for its other cases and «ابن» without the preposition: an author line has «لأبي حيان» or «لابن سعدي», and a
 * reader types «أبو حيان», «أبي حيان» or «ابن سعدي». The words are too short for the engine to match them inside
 * another.
 */
private fun String.withPlainNames(): String = split(' ').joinToString(" ") { PLAIN_NAMES[it] ?: it }

private val PLAIN_NAMES: Map<String, String> =
    buildMap {
        for (preposition in listOf("", "ل")) {
            for (stem in listOf("أب", "اب")) {
                for (case in listOf("و", "ي", "ى", "ا")) put(preposition + stem + case, "أبو")
            }
        }
        put("لابن", "ابن")
    }

/** «القرن الثامن 8 الهجري»: the number for a query that has it in digits. */
private fun centuryName(century: Int): String = "القرن ${CENTURIES[century - 1]} $century الهجري"

/**
 * The century a query names («القرن الثامن»، «القرن الهجري الثامن»، «القرن ٨»), `null` for one that names none. «القرن
 * الثالث» is the third even while «عشر» is still to be typed.
 */
private fun centuryIn(query: String): Int? {
    val named = searchWords(query).dropWhile { it != CENTURY }.filterNot { it == CENTURY || it == HIJRI }
    // The last one that fits: «الثالث عشر» begins with «الثالث».
    val index = CENTURY_WORDS.indexOfLast { named.take(it.size) == it }
    return if (index >= 0) index + 1 else named.firstOrNull()?.toIntOrNull()
}

private const val CENTURY = "قرن"
private const val HIJRI = "هجري"
private val CENTURIES =
    listOf("الأول", "الثاني", "الثالث", "الرابع", "الخامس", "السادس", "السابع", "الثامن", "التاسع", "العاشر") +
        listOf("الحادي عشر", "الثاني عشر", "الثالث عشر", "الرابع عشر", "الخامس عشر")
private val CENTURY_WORDS = CENTURIES.map(::searchWords)
