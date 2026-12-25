package com.haithamassoli.aywabayan.ui.study.tafsir

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.mushaf.printedWord
import com.haithamassoli.aywabayan.core.mushaf.textWord

/**
 * Where word [word] of the printed page, numbered as its word boxes are, stands in the Uthmani [text] of ayah [key]:
 * the range of its letters, or `null` where the text has no such word.
 *
 * [textWord] says which word of the text it is. The «۞» that opens a quarter is joined to the first word by a no-break
 * space: the range starts after it, on the word itself.
 */
internal fun printedWordRange(
    key: AyahKey,
    text: String,
    word: Int,
): IntRange? {
    // Below 1 there is no such word, nor for the basmala's words of 2:1, as past the last one.
    val token = if (word < 1) 0 else WordRef(key, word).textWord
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
    val second = key == YASIN_SPLIT && token == 1 && offset >= text.indexOf(YASIN_SECOND)
    return if (second) 2 else key.printedWord(token).word
}

private val YASIN_SPLIT = AyahKey(36, 22)

/** Where the page cuts «وَمَالِيَ»: «وَمَا» is its first word, «لِيَ» its second. */
private const val YASIN_SECOND = 'ل'
private const val NO_BREAK_SPACE = '\u00A0'

// A word runs between plain spaces; the no-break space that joins «۞» to its word is inside it.
private val WORD = Regex("[^ ]+")
