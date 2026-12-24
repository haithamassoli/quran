package com.haithamassoli.aywabayan.core.tafsirsearch

import com.haithamassoli.aywabayan.core.text.ArabicNormalizer

// How the text search of the tafsirs reads words: the same for the text it indexes, the query and the words it
// highlights, so a word found is always a word shown. Changing a rule here changes every index: bump
// TafsirIndex.FORMAT with it (SearchWordsTest holds the rules in place).

/**
 * A word of a text: the characters `start until end` of it, tashkeel included.
 *
 * @property base the word as typed on a plain keyboard, without the article and the prefixes joined to it.
 * @property stem [base] without its suffixes too: what two forms of one word share.
 */
class SearchWord(
    val start: Int,
    val end: Int,
    val base: String,
    val stem: String,
)

/** The Arabic words of [text], in order. Everything else, markup and digits included, only separates them. */
fun searchWords(text: String): List<SearchWord> {
    val words = mutableListOf<SearchWord>()
    val letters = StringBuilder()
    var start = -1
    var end = 0

    fun close() {
        if (letters.isNotEmpty()) {
            val word = letters.toString()
            words += SearchWord(start, end, baseOf(word), stemOf(word))
            letters.clear()
        }
        start = -1
    }

    for (i in text.indices) {
        val char = text[i]
        val letter = foldedLetter(char)
        when {
            letter == NOT_A_LETTER -> {
                // A mark on a letter belongs to its word; one standing alone starts none.
                if (!ArabicNormalizer.isMark(char)) {
                    close()
                } else if (start != -1) {
                    end = i + 1
                }
            }

            else -> {
                if (start == -1) start = i
                end = i + 1
                if (letter != DROPPED) letters.append(letter)
            }
        }
    }
    close()
    return words
}

/**
 * [char] as every spelling of it is indexed: [ArabicNormalizer]'s letters, and past it the carriers of the hamza as
 * the letters they stand on, with a hamza on its own [DROPPED]. «مسؤول» and «مسئول», «شيء» and «شي» are then one word.
 */
private fun foldedLetter(char: Char): Char =
    when (char) {
        'ء' -> DROPPED
        'ؤ' -> 'و'
        'ئ' -> 'ي'
        in 'آ'..'غ', in 'ف'..'ي', 'ٱ', 'ی', 'ک' -> ArabicNormalizer.fold(char)
        else -> NOT_A_LETTER
    }

/** [word] without «و» and the article joined to it, as long as a word is left. */
private fun baseOf(word: String): String {
    val bare = withoutWaw(word)
    val prefix = PREFIXES.firstOrNull { bare.startsWith(it) && bare.length - it.length >= MIN_BASE }
    return if (prefix == null) bare else bare.substring(prefix.length)
}

/**
 * A light stem in the manner of Larkey's light10: one prefix off, then up to two suffixes, never below
 * [MIN_STEM] letters. It does not look for roots: joining every word of a root brings back far more than was asked.
 */
private fun stemOf(word: String): String {
    var stem = withoutWaw(word)
    PREFIXES.firstOrNull { stem.startsWith(it) && stem.length - it.length >= MIN_STEM }?.let {
        stem = stem.substring(it.length)
    }
    repeat(MAX_SUFFIXES) {
        val suffix = SUFFIXES.firstOrNull { stem.endsWith(it) && stem.length - it.length >= MIN_STEM } ?: return stem
        stem = stem.substring(0, stem.length - suffix.length)
    }
    return stem
}

private fun withoutWaw(word: String): String =
    if (word.length >= MIN_WITH_WAW && word[0] == 'و') word.substring(1) else word

/**
 * Words a question is asked with, in standard Arabic and in the dialects, and the ones every search of a tafsir could
 * carry («آية»، «سورة»): they say nothing of what is looked for.
 */
internal val STOP_WORDS: Set<String> =
    (
        "في من على عن إلى أن لا ما هو هي هذا هذه ذلك التي الذي الذين أو ثم قد كان كل أي أية إيه آيات الآية الآيات " +
            "قال تعالى سورة و مع إذا لم لن هل كيف لماذا متى أين كم بين عند يا إنه أنها حكم اللي عليه فيه فيها " +
            "ليش ليه علاش وش شنو شو فين وين إمتى إزاي كيفاش شلون قديش شحال مين شكون دلوقتي هلق " +
            "بدي عايز عاوز أبغى"
    ).split(' ').mapTo(mutableSetOf()) { it.folded() }

/** The letters of [this] word as [searchWords] reads them, prefixes and all. */
private fun String.folded(): String =
    buildString {
        for (char in this@folded) {
            val letter = foldedLetter(char)
            if (letter != NOT_A_LETTER && letter != DROPPED) append(letter)
        }
    }

/** The words of [query] that say what is looked for; all of them when it has nothing but [STOP_WORDS]. */
internal fun meaningfulWords(query: String): List<SearchWord> {
    val words = searchWords(query)
    return words.filter { query.substring(it.start, it.end).folded() !in STOP_WORDS }.ifEmpty { words }
}

private const val NOT_A_LETTER = '\u0000'
private const val DROPPED = '\u0001'
private const val MIN_BASE = 2
private const val MIN_STEM = 3
private const val MIN_WITH_WAW = 5
private const val MAX_SUFFIXES = 2
private val PREFIXES = listOf("وال", "فال", "بال", "كال", "لل", "ال")
private val SUFFIXES =
    "هما كما تما ها ان ات ون ين وا هم هن كم نا يه ته ه ي ا ت".split(' ')
