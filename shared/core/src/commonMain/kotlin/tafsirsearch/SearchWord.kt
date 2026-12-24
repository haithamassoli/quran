package com.haithamassoli.aywabayan.core.tafsirsearch

import com.haithamassoli.aywabayan.core.text.ArabicNormalizer

// How the text search of the tafsirs reads words: the same for the text it indexes, the query and the words it
// highlights, so a word found is always a word shown. Changing a rule here changes every index: bump
// TafsirIndex.FORMAT with it (SearchWordsTest holds the rules in place).

/**
 * A word of a text: the characters `start until end` of it, tashkeel included.
 *
 * @property base the word as typed on a plain keyboard, without the article and the prefixes joined to it.
 * @property stem [base] without its suffixes too: what two forms of one word share. One base has one stem.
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
    val letters = WordLetters()
    var start = -1
    var end = 0

    fun close() {
        val word = letters.take()
        if (word.isNotEmpty()) {
            val base = baseOf(word)
            words += SearchWord(start, end, base, stemOf(base))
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
                    if (char == DAGGER_ALEF) letters.addDagger(text[i - 1])
                }
            }

            else -> {
                if (start == -1) start = i
                end = i + 1
                letters.add(char, letter)
            }
        }
    }
    close()
    return words
}

/**
 * The letters of one word, a quotation in the spelling of the mushaf read as it is typed today: «ٱلرِّبَوٰا۟» is «الربا»,
 * «ٱلصَّلَوٰةَ» «الصلاة», «ٱلتَّوْرَىٰةَ» «التوراة» and «ٱلسَّمَٰوَٰتِ» «السماوات». Several of the downloaded books quote so.
 */
private class WordLetters {
    private val typed = StringBuilder()

    /** The word without its dagger alefs, for the words that are written without that alef to this day. */
    private val bare = StringBuilder()
    private var daggers = false

    /** The last letter is «ىٰ», which is an alef unless it ends the word. */
    private var yehIsAlef = false

    /** The last character is «ء», which [baseOf] may need; or «ى», which tells «على» from «علي». */
    private var ending = NOT_A_LETTER

    fun add(
        char: Char,
        letter: Char,
    ) {
        ending = char
        if (letter == DROPPED) return
        if (yehIsAlef) typed[typed.lastIndex] = ALEF
        yehIsAlef = false
        val kept = if (char in HAMZA_ALEFS) HAMZA_ALEF else letter
        bare.append(kept)
        // The silent alef after the «وٰ» of «ٱلرِّبَوٰا۟».
        val silent = char == ALEF && daggers && typed.lastOrNull() == ALEF
        if (!silent) typed.append(kept)
    }

    /** A dagger alef right after [previous], a letter or its mark. */
    fun addDagger(previous: Char) {
        daggers = true
        when {
            typed.isEmpty() -> {}

            previous == 'و' -> {
                typed[typed.lastIndex] = ALEF
            }

            previous == ALEF_MAQSURA -> {
                yehIsAlef = true
            }

            typed.last() != ALEF -> {
                typed.append(ALEF)
            }
        }
    }

    /** The word, with «ء» when it ends in one and [HAMZA_ALEF] for any alef that carries one, and a fresh start for the next one. */
    fun take(): String {
        val unwritten = !daggers || DAGGER_UNWRITTEN.matchesAt(bare, 0)
        val letters = if (unwritten) bare.toString() else typed.toString()
        val word =
            when {
                letters.isEmpty() -> letters
                ending == HAMZA[0] -> letters + HAMZA
                ending == 'ة' && letters == "والديه" -> letters.drop(1)
                ending == ALEF_MAQSURA && ON.matches(letters) -> letters.dropLast(1) + ALEF_MAQSURA
                else -> letters
            }
        typed.clear()
        bare.clear()
        daggers = false
        yehIsAlef = false
        ending = NOT_A_LETTER
        return word
    }

    private companion object {
        const val ALEF = 'ا'
        const val ALEF_MAQSURA = 'ى'

        /** «على», the one word that its «ى» alone keeps from being another: the name «علي». */
        val ON = Regex("[وف]?علي")

        /** «هذا»، «ذلك»، «لكن»، «إله»، «أولئك»، «هؤلاء»، «الرحمن» and «الله», after the letters joined to them. */
        val DAGGER_UNWRITTEN = Regex("[وفبكلا]{0,3}(هذ|هولا|ذلك|لكن|[اأ]له|لله|[اأ]وليك|رحمن)")
    }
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

/**
 * [typed] without «و» and the article joined to it, as long as a word is left. A hamza at its end is kept only where two
 * letters would be left, for without it «الماء» is «ما» and «الفيء» «في»; and in «آلاء», which would be «إلا».
 */
private fun baseOf(typed: String): String {
    val base = (if (PARENT.matches(typed)) typed else withoutArticle(withoutWaw(typed))).replace(HAMZA_ALEF, 'ا')
    return if (base.length > MIN_STEM && base != "الاء") base.removeSuffix(HAMZA) else base
}

private fun withoutArticle(word: String): String {
    val prefix = PREFIXES.firstOrNull { word.startsWith(it) && word.length - it.length >= MIN_BASE } ?: return word
    val rest = word.substring(prefix.length)
    return when {
        // «الوسواس» loses the «و» that «وسواس» does.
        rest.length > MIN_BASE -> {
            if (rest.startsWith("والد")) rest else withoutWaw(rest)
        }

        // «المنّ» is not «من» nor «الله» «له»: the article stays, and is the same after «و» or «ل». It is written with
        // the letter of no other word, or «الأم» would be «آلام».
        rest.replace(HAMZA_ALEF, 'ا') in PARTICLES -> {
            if (rest == "له" || prefix in PLAIN_ARTICLES) "$KEPT_ARTICLE$rest" else word
        }

        // Two letters are a word («الحج»، «الدم») unless the second is an ending: «الفت» and «بالغة» have no article.
        rest == "حي" || rest.last() !in ENDINGS -> {
            rest
        }

        else -> {
            word
        }
    }
}

/**
 * A light stem in the manner of Larkey's light10: up to two suffixes off the [base], never below [MIN_STEM] letters. It
 * does not look for roots: joining every word of a root brings back far more than was asked. It is made of the base
 * alone, so whatever finds a word by its base finds its stem too.
 */
internal fun stemOf(base: String): String {
    if (ON_SOMEONE.matches(base)) return "على"
    var stem = base
    repeat(MAX_SUFFIXES) {
        val suffix = SUFFIXES.firstOrNull { stem.endsWith(it) && stem.length - it.length >= MIN_STEM }
        stem = stem.removeSuffix(suffix.orEmpty())
    }
    return stem
}

private fun withoutWaw(word: String): String =
    if (word.removeSuffix(HAMZA).length >= MIN_WITH_WAW && word[0] == 'و') word.substring(1) else word

/**
 * Words a question is asked with, in standard Arabic and in the dialects, and the ones every search of a tafsir could
 * carry («آية»، «سورة»): they say nothing of what is looked for.
 */
internal val STOP_WORDS: Set<String> =
    (
        "في من على عن إلى أن لا ما هو هي هذا هذه ذلك التي الذي الذين أو ثم قد كان كل أي أية إيه آيات الآية الآيات " +
            "قال تعالى سورة و مع إذا لم لن هل كيف لماذا متى أين كم بين عند يا إنه أنها حكم اللي عليه فيه فيها " +
            "فى الذى التى اى اللى الي متي ليش ليه علاش وش شنو شو فين وين إمتى إزاي كيفاش شلون قديش شحال مين " +
            "شكون دلوقتي هلق بدي عايز عاوز أبغى"
    ).split(' ').mapTo(mutableSetOf()) { it.asTyped() }

/**
 * The letters of [this] word, closer to how it was typed than [searchWords] reads them: «علي» is no «على» and «ماء» no
 * «ما», and a stop word that takes a name with it cannot be searched around.
 */
private fun String.asTyped(): String =
    buildString {
        for (char in this@asTyped) {
            val letter = if (char in "ءؤئى") char else foldedLetter(char)
            if (letter != NOT_A_LETTER) append(letter)
        }
    }

/**
 * [this] word of [query] as if its «ال» were «أل» or «إل»: «الياس» is the despair and the prophet, and most readers type no
 * hamza. `null` for a word without an article, or typed as one that has none, and for «الله», which nobody means
 * otherwise: the few passages on «آلله أذن لكم» would come before all that was asked.
 */
internal fun SearchWord.withoutAnArticle(query: String): SearchWord? {
    val typed = query.substring(start, end)
    return if (typed.startsWith("ال") &&
        base != "${KEPT_ARTICLE}له"
    ) {
        searchWords(typed.replaceFirst('ا', HAMZA_ALEF)).single()
    } else {
        null
    }
}

/** The words of [query] that say what is looked for; all of them when it has nothing but [STOP_WORDS]. */
internal fun meaningfulWords(query: String): List<SearchWord> {
    val words = searchWords(query)
    return words.filter { query.substring(it.start, it.end).asTyped() !in STOP_WORDS }.ifEmpty { words }
}

private const val DAGGER_ALEF = '\u0670'
private const val NOT_A_LETTER = '\u0000'
private const val DROPPED = '\u0001'
private const val HAMZA = "ء"

/** An alef with a hamza until the article is off: «ألوان» and «إلياس» have none. Every spelling is one after it. */
private const val HAMZA_ALEF = 'أ'
private const val HAMZA_ALEFS = "أإآ"
private const val KEPT_ARTICLE = "ٱل"
private const val MIN_BASE = 2
private const val MIN_STEM = 3
private const val MIN_WITH_WAW = 5
private const val MAX_SUFFIXES = 2
private val PREFIXES = listOf("وال", "فال", "بال", "كال", "لل", "ال")
private val PLAIN_ARTICLES = setOf("وال", "لل", "ال")

/** Two letters that are a word of their own when no article is before them. */
private val PARTICLES =
    "من هم له ما في ان ام لم لن هي كم عن لا او قد ذي تي اي اذ هل بل لي لك بي به مع كي لو".split(' ').toSet()

// Both end in «$»: in JavaScript `matches` stops at the first of the endings that fits («ه» of «هم») and tries no other.

/** «عليه» and «عليكم» are «على», not the name «علي». */
private val ON_SOMEONE = Regex("[وف]?علي(ه|ها|هما|هم|هن|ك|كما|كم|نا)$")

/** What ends a word that only looks as if it had an article. */
private const val ENDINGS = "هاتيء"

/** «والدي» and «والديه»: the «و» is their own. «والدين» stays «و» and «الدين», and «والدية» is the blood money. */
private val PARENT = Regex("والد(ي|ه|ك|ان|ات|ت?ها|ت?هما?|ت?كم|ت?نا|ت[هيك]|ي[هك]|يها|يهما?|يكم)$")
private val SUFFIXES =
    "هما كما تما ها ان ات ون ين وا هم هن كم نا يه ته ه ي ا ت".split(' ')
