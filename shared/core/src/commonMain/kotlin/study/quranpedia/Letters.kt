package com.haithamassoli.aywabayan.core.study.quranpedia

/** The letters of a text without marks, spaces and alefs, which the editions write differently from the mushaf. */
internal class Letters(
    val letters: String,
    /** Where each letter stands in the text; for the first of a word, where that word begins. */
    val offsets: IntArray,
    val startsWord: BooleanArray,
) {
    fun isWordEnd(index: Int): Boolean = index == letters.length || startsWord[index]

    /**
     * Whether [words] stand here as whole words, a joined «و», «ف» or «يا» aside: «حور عين» is in «وحور عين», but
     * «إن الله» is not in «من الله».
     */
    fun hasWords(words: String): Boolean =
        generateSequence(letters.indexOf(words)) { letters.indexOf(words, it + 1) }
            .takeWhile { it >= 0 }
            .any { at ->
                val isJoined = at > 0 && startsWord[at - 1] && letters[at - 1] in JOINED
                (startsWord[at] || isJoined) && isWordEnd(at + words.length)
            }
}

internal fun lettersOf(text: String): Letters {
    val letters = StringBuilder(text.length)
    val offsets = IntArray(text.length)
    val startsWord = BooleanArray(text.length)
    var isStart = true
    var inWord = false
    var word = 0
    var inNote = false
    for (i in text.indices) {
        val char = text[i]
        if (char == NOTE_OPEN) inNote = true
        if (char == NOTE_CLOSE) inNote = false
        val letter = if (inNote) null else skeleton(char)
        if (letter != null && isStart && !inWord) word = i
        inWord = letter != null || (inWord && char.isMark())
        when {
            letter == null -> {
                if (!char.isMark()) isStart = true
            }

            letter != ALEF -> {
                offsets[letters.length] = if (isStart) word else i
                startsWord[letters.length] = isStart
                letters.append(letter)
                isStart = false
            }
        }
    }
    return Letters(letters.toString(), offsets, startsWord)
}

private fun skeleton(char: Char): Char? =
    when (char) {
        'ا', 'أ', 'إ', 'آ', 'ٱ', 'ء' -> ALEF
        'ؤ' -> 'و'
        'ئ', 'ى' -> 'ي'
        'ة' -> 'ه'
        in 'ب'..'غ', in 'ف'..'ي' -> char
        else -> null
    }

private fun Char.isMark(): Boolean =
    this in '\u064B'..'\u065F' || this == '\u0670' || this == 'ـ' || this in '\u06D6'..'\u06ED'

private const val ALEF = 'ا'

// «يا» has lost its alef in [lettersOf].
private const val JOINED = "وفي"
