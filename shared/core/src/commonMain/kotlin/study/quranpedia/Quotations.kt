package com.haithamassoli.aywabayan.core.study.quranpedia

import com.haithamassoli.aywabayan.core.AyahKey

/** Finds the first words of an ayah in [pages], and tells them from those of the ayahs around it. */
internal class Quotations(
    private val pages: List<Page>,
    private val ayahText: (AyahKey) -> String?,
) {
    // Neighbouring ayahs look at the same pages and are compared with one another.
    private val spreads = mutableMapOf<Int, Spread>()
    private val words = mutableMapOf<AyahKey, Letters>()

    /** The quotations of [key], each with whether an ayah before it begins with the same words. */
    fun of(
        key: AyahKey,
        page: Int,
    ): Sequence<Pair<Quote, Boolean>> {
        val own = wordsOf(key)
        if (own.letters.length < SHORTEST) return emptySequence()
        words.keys.removeAll { it.surah < key.surah }
        // The pages are gone through in order, and their letters take several times the room of their text.
        spreads.keys.removeAll { it < page }
        val spread = spreads.getOrPut(page) { Spread(page, pages) }
        return spread.find(own).mapNotNull { quote ->
            val others = neighbours(key).map { it to spread.matched(wordsOf(it), quote.index) }
            val isShared = others.any { (other, length) -> other < key && length == quote.matched }
            if (others.any { it.second > quote.matched }) null else quote to isShared
        }
    }

    /**
     * How many letters the line at [at] quotes of [key], whose number it begins with. Further into the line it takes
     * more of them, as words of the commentary can agree with an ayah by chance.
     */
    fun lettersBehindNumber(
        key: AyahKey,
        at: Place,
    ): Int {
        val near = letters(key, at, LEAD_IN)
        if (near >= FEW) return near
        return letters(key, at, REPORT_LENGTH).takeIf { it >= LIKELY } ?: lettersWithin(key, at)
    }

    /** How long the first quotation on the line at [at] is, when it is from the middle of [key]. */
    private fun lettersWithin(
        key: AyahKey,
        at: Place,
    ): Int {
        val line =
            pages[at.page]
                .content.text
                .substring(at.offset)
                .substringBefore('\n')
                .take(REPORT_LENGTH)
        val quote = lettersOf(line.substringAfter(QUOTE_OPEN, "").substringBefore(QUOTE_CLOSE)).letters
        return if (quote.length >= FEW && wordsOf(key).hasWords(quote)) quote.length else 0
    }

    /** The longest quotation of [key] that starts no more than [within] characters into the line at [at]. */
    fun letters(
        key: AyahKey,
        at: Place,
        within: Int,
    ): Int {
        val end =
            pages[at.page]
                .content.text
                .indexOf('\n', at.offset)
                .let { if (it < 0) Int.MAX_VALUE else it }
        return of(key, at.page)
            .filter { (quote) ->
                quote.at.page == at.page && quote.at.offset in at.offset..minOf(end, at.offset + within)
            }.maxOfOrNull { (quote) -> if (quote.isWholeAyah) maxOf(quote.length, LIKELY) else quote.length } ?: 0
    }

    private fun wordsOf(key: AyahKey): Letters = words.getOrPut(key) { lettersOf(ayahText(key).orEmpty()) }
}

/** The ayahs of the same surah that a quotation of [key] is compared with. */
internal fun neighbours(key: AyahKey): List<AyahKey> =
    (key.ayah - NEARBY..key.ayah + NEARBY).filter { it != key.ayah }.mapNotNull { AyahKey.of(key.surah, it) }

// In letters: about three words and one.
internal const val LIKELY = 9
internal const val FEW = 4

// How far into a line a quotation may be to stand at its start.
internal const val LEAD_IN = 45

private const val NEARBY = 8
