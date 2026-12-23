package com.haithamassoli.aywabayan.core.study.quranpedia

/** The first words of an ayah, quoted [at] this place. */
internal class Quote(
    /** Where the quotation starts in the letters of its [Spread]. */
    val index: Int,
    val at: Place,
    /** How many letters agree with the ayah, and how many of them make whole words. */
    val matched: Int,
    val length: Int,
    val isWholeAyah: Boolean,
    val endsLine: Boolean,
)

/** The letters of a page behind those of the page before it: a quotation can begin on one and end on the other. */
internal class Spread(
    private val page: Int,
    private val pages: List<Page>,
) {
    private val before = if (page > 0) lettersOf(pages[page - 1].content.text) else null
    private val own = lettersOf(pages[page].content.text)
    private val letters = before?.letters.orEmpty() + own.letters
    private val turn = letters.length - own.letters.length

    fun find(words: Letters): Sequence<Quote> {
        val start = words.letters.take(SHORTEST)
        return generateSequence(letters.indexOf(start)) { letters.indexOf(start, it + 1) }
            .takeWhile { it >= 0 }
            .filter { startsWord(it) }
            .map { at ->
                val matched = matched(words, at)
                val length = (matched downTo 1).first { (words.isWordEnd(it) && isWordEnd(at + it)) || it == 1 }
                val isWhole = matched == minOf(LONGEST, words.letters.length)
                Quote(at, placeOf(at), matched, length, isWhole, endsLine(at, at + length))
            }
    }

    /** How many letters of [words] stand at [index], [LONGEST] at most. */
    fun matched(
        words: Letters,
        index: Int,
    ): Int {
        val most = minOf(LONGEST, words.letters.length, letters.length - index)
        return (0 until most).firstOrNull { letters[index + it] != words.letters[it] } ?: most
    }

    private fun isWordEnd(index: Int): Boolean = index == letters.length || startsWord(index)

    private fun startsWord(index: Int): Boolean =
        if (index < turn) before!!.startsWord[index] else own.startsWord[index - turn]

    private fun placeOf(index: Int): Place =
        if (index < turn) Place(page - 1, before!!.offsets[index]) else Place(page, own.offsets[index - turn])

    /** Whether nothing but «الآية» follows on the line of the quotation from [start] to [end]. */
    private fun endsLine(
        start: Int,
        end: Int,
    ): Boolean {
        if (end >= letters.length || letters.startsWith(AYAH, end)) return true
        val from = placeOf(start)
        val next = placeOf(end)
        return from.page != next.page || pages[from.page].content.text.indexOf('\n', from.offset) in 0..next.offset
    }
}

// In the letters of [lettersOf]: «الآية».
private const val AYAH = "ليه"

// In letters: about ten words and one.
private const val LONGEST = 40
internal const val SHORTEST = 3
