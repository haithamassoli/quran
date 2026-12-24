package com.haithamassoli.aywabayan.core.tafsirsearch

import com.haithamassoli.aywabayan.core.text.ArabicNormalizer

/**
 * What the tafsirs call the things readers ask about in the words of today: «اكتئاب» is «الغم» and «ضيق الصدر» there.
 * Built from the text of `dictionary.txt`, one `asked، asked = said، said` per line under `[section]` headings, which
 * a reviewer reads and corrects as it is. An asked word with [ALONE] after it, «حمل*», is widened only when it is the
 * whole question: «حمل الأمانة» is not about a pregnancy.
 *
 * It only widens a search. The reader sees the words it added and can search without them.
 */
class SearchDictionary(
    text: String,
) {
    /** Words said in the tafsirs for words asked. [shown] is false for forms of the asked word itself. */
    internal class Entry(
        val said: List<String>,
        val shown: Boolean,
    )

    private val entries = HashMap<List<String>, Entry>()

    /** What only holds for a question that has nothing else. */
    private val alone = HashMap<List<String>, Entry>()
    private var longest = 0

    init {
        var shown = true
        for (line in text.lineSequence().map { it.trim() }) {
            when {
                line.isEmpty() || line.startsWith('#') -> {}

                line.startsWith('[') -> {
                    shown = line != FORMS_SECTION
                }

                else -> {
                    add(line, shown)
                }
            }
        }
    }

    private fun add(
        line: String,
        shown: Boolean,
    ) {
        val sides = line.split('=')
        require(sides.size == 2) { "Not «asked = said»: $line" }
        val said = sides[1].terms()
        for (term in sides[0].terms()) {
            val key = meaningfulWords(term).map { keyOf(term.substring(it.start, it.end)) }
            val into = if (term.endsWith(ALONE)) alone else entries
            into[key] = Entry(said, shown).joinedTo(into[key])
            longest = maxOf(longest, key.size)
        }
    }

    /** The entry for words [from] on of [words], each a [keyOf], that covers the most of them, with how many it covers. */
    internal fun longestMatch(
        words: List<String>,
        from: Int,
    ): Pair<Int, Entry>? {
        for (count in minOf(longest, words.size - from) downTo 1) {
            val key = words.subList(from, from + count).toList()
            val whole = if (count == words.size) alone[key] else null
            val entry = entries[key]?.joinedTo(whole) ?: whole
            if (entry != null) return count to entry
        }
        return null
    }

    /** A form of the word («نبي = الأنبياء») joins what [other] says for it, and stays silent beside it. */
    private fun Entry.joinedTo(other: Entry?): Entry =
        if (other == null) this else Entry(other.said + said, other.shown || shown)

    private fun String.terms(): List<String> = split('،').map { it.trim() }.filter { it.isNotEmpty() }

    companion object {
        /**
         * What [word] is filed under: its base, not its stem, for «بيرة» and «بئر» share one and a well must not bring
         * back wine. Without any hamza and without a second article, «إلحاد», «الحاد» and «الإلحاد» are one.
         */
        internal fun keyOf(word: String): String {
            val base = searchWords(ArabicNormalizer.normalize(word)).single().base
            return if (base.startsWith("ال") && base.length > SHORTEST_WITH_ARTICLE) base.substring(2) else base
        }

        private const val SHORTEST_WITH_ARTICLE = 4
        private const val ALONE = '*'
        private const val FORMS_SECTION = "[صيغ الكلمة نفسها]"
    }
}
