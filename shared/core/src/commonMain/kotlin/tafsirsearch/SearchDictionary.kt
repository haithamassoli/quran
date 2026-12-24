package com.haithamassoli.aywabayan.core.tafsirsearch

/**
 * What the tafsirs call the things readers ask about in the words of today: «اكتئاب» is «الغم» and «ضيق الصدر» there.
 * Built from the text of `dictionary.txt`, one `asked، asked = said، said` per line under `[section]` headings, which
 * a reviewer reads and corrects as it is.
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
            val key = keyOf(meaningfulWords(term))
            val known = entries[key]
            // A form of the word («نبي = الأنبياء») joins what an entry above it says, and stays silent beside it.
            entries[key] = if (known == null) Entry(said, shown) else Entry(known.said + said, known.shown || shown)
            longest = maxOf(longest, key.size)
        }
    }

    /** The entry for words [from] on of [words] that covers the most of them, with how many it covers. */
    internal fun longestMatch(
        words: List<SearchWord>,
        from: Int,
    ): Pair<Int, Entry>? {
        for (count in minOf(longest, words.size - from) downTo 1) {
            entries[keyOf(words.subList(from, from + count))]?.let { return count to it }
        }
        return null
    }

    // By base, not by stem: «بيرة» and «بئر» share a stem, and a well must not bring back wine.
    private fun keyOf(words: List<SearchWord>): List<String> = words.map { it.base }

    private fun String.terms(): List<String> = split('،').map { it.trim() }.filter { it.isNotEmpty() }

    companion object {
        private const val FORMS_SECTION = "[صيغ الكلمة نفسها]"
    }
}
