package com.haithamassoli.aywabayan.ui.study.tafsir

import com.haithamassoli.aywabayan.core.AyahKey

/**
 * Where word [word] of the printed page, numbered as its word boxes are, stands in the Uthmani [text] of ayah [key]:
 * the range of its letters, or `null` where the text has no such word.
 *
 * The text separates its words with plain spaces, and its words are the printed ones one for one (checked against
 * every ayah of the pack), but for two ayahs: the boxes of 2:1 count the four words of the basmala printed above
 * «الٓمٓ», which the ayah's text leaves out, and the boxes of 36:22 cut «وَمَالِيَ» in two. The «۞» that opens a quarter
 * is joined to the first word by a no-break space: the range starts after it, on the word itself.
 */
internal fun printedWordRange(
    key: AyahKey,
    text: String,
    word: Int,
): IntRange? {
    val token =
        when (key) {
            BAQARAH_OPENING -> word - BASMALA_WORDS
            YASIN_SPLIT -> if (word <= 2) 1 else word - 1
            else -> word
        }
    // Below 1 (the basmala's words of 2:1) there is no such word, as past the last one.
    val range = WORD.findAll(text).elementAtOrNull(token - 1)?.range ?: return null
    val joined = text.lastIndexOf(NO_BREAK_SPACE, range.last)
    return if (joined >= range.first) joined + 1..range.last else range
}

/**
 * The word of the printed page under character [offset] of the Uthmani [text] of ayah [key], the inverse of
 * [printedWordRange]: the word a press on the text studies. The space after a word counts as the word, and the «۞»
 * joined to it too. Past the last word it is the last one.
 */
internal fun printedWordAt(
    key: AyahKey,
    text: String,
    offset: Int,
): Int {
    val token =
        WORD
            .findAll(text)
            .takeWhile { it.range.first <= offset }
            .count()
            .coerceAtLeast(1)
    return when (key) {
        BAQARAH_OPENING -> token + BASMALA_WORDS
        YASIN_SPLIT -> if (token == 1 && offset < text.indexOf(YASIN_SECOND)) 1 else token + 1
        else -> token
    }
}

private val BAQARAH_OPENING = AyahKey(2, 1)
private val YASIN_SPLIT = AyahKey(36, 22)
private const val BASMALA_WORDS = 4

/** Where the page cuts «وَمَالِيَ»: «وَمَا» is its first word, «لِيَ» its second. */
private const val YASIN_SECOND = 'ل'
private const val NO_BREAK_SPACE = '\u00A0'

// A word runs between plain spaces; the no-break space that joins «۞» to its word is inside it.
private val WORD = Regex("[^ ]+")
