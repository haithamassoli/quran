package com.haithamassoli.aywabayan.core.practice

/**
 * The one sound a pronunciation note is about: [expected] as the word has it, and what was [heard] in its place,
 * `null` when a short vowel was left out. Both are an Arabic letter, or the sign of a vowel ([vowelId]).
 */
data class Slip(
    val expected: String,
    val heard: String?,
) {
    companion object {
        /**
         * Compares the engine's phonemes. They are not text to show, so anything but a single changed letter or vowel,
         * or a single short vowel left out inside the word, gives `null`: the note then says only its kind.
         *
         * [expected] is the word as it is joined to the next, while [observed] may come from its form at a stop. A
         * change that does not fit the [kind] is that difference and not what the reader did, so it gives `null` too.
         */
        fun of(
            kind: String,
            expected: String?,
            observed: String?,
        ): Slip? {
            if (expected.isNullOrEmpty() || observed.isNullOrEmpty()) return null
            val word = expected.inLetters()
            val said = observed.inLetters()
            return when (kind) {
                "short_vowel" -> changed(word, said) { it in SHORT_VOWELS } ?: leftOut(word, said)
                "long_vowel" -> changed(word, said) { it in LONG_VOWELS }
                "vowel_length" -> changed(word, said) { it in SIGNS }
                in CheckGroup.LETTERS.classes -> changed(word, said) { it in LETTERS }
                else -> null
            }
        }

        /** Whether a saved [sign] is one [of] gives: a file is not trusted to hold text the app would show as is. */
        fun isSign(sign: String): Boolean = sign.length == 1 && (sign[0] in LETTERS || sign[0] in SIGNS.values)

        private fun changed(
            expected: String,
            observed: String,
            fits: (Char) -> Boolean,
        ): Slip? {
            val changes = expected.zip(observed).filter { (wanted, heard) -> wanted != heard }
            if (expected.length != observed.length || changes.size != 1) return null
            val (wanted, heard) = changes.single()
            return if (fits(wanted) && fits(heard)) Slip(sign(wanted), sign(heard)) else null
        }

        private fun leftOut(
            expected: String,
            observed: String,
        ): Slip? {
            if (expected.length != observed.length + 1) return null
            val at = expected.indices.first { it == observed.length || expected[it] != observed[it] }
            // At an edge the vowel may be dropped rightly: a reader stops on a sukun, or joins the word before.
            val inside = at in 1 until expected.lastIndex && expected[at - 1] in LETTERS
            val short = expected[at] in SHORT_VOWELS
            val rest = expected.substring(at + 1) == observed.substring(at)
            return if (inside && short && rest) Slip(sign(expected[at]), null) else null
        }

        private fun String.inLetters() = map { FORMS[it] ?: it }.joinToString("")

        private fun sign(phoneme: Char): String = (SIGNS[phoneme] ?: phoneme).toString()
    }
}

/** Names a vowel's sign for the apps' own words («الفتحة»…); `null` for a letter, which is shown as it is. */
fun vowelId(sign: String): String? = VOWELS[sign.singleOrNull()]

private val LETTERS = 'ء'..'ي'
private const val SHORT_VOWELS = "aiu"
private const val LONG_VOWELS = "āīū"

/**
 * The forms of a letter the engine tells apart, by the letter a reader knows: the heavy lam and ra, and the letters of
 * qalqalah with their release. The concealed nasals ŋ and ɱ are left out, so a change of one gives no [Slip]: ŋ is a
 * noon or a tanween, and ɱ either of them before a ba or a written meem, so no letter is sure to be in the word.
 */
private val FORMS = mapOf('ɫ' to 'ل', 'ʀ' to 'ر', 'Q' to 'ق', 'T' to 'ط', 'B' to 'ب', 'J' to 'ج', 'D' to 'د')

/** The engine's vowels. The long ones take signs outside [LETTERS], so a long alif is never read as a letter. */
private val SIGNS =
    mapOf(
        'a' to '\u064E',
        'i' to '\u0650',
        'u' to '\u064F',
        'ā' to '\u0670',
        'ī' to '\u06E6',
        'ū' to '\u06E5',
    )

private val VOWELS =
    mapOf(
        '\u064E' to "fatha",
        '\u0650' to "kasra",
        '\u064F' to "damma",
        '\u0670' to "alif",
        '\u06E6' to "ya",
        '\u06E5' to "waw",
    )
