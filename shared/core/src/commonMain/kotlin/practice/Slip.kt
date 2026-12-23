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
         */
        fun of(
            kind: String,
            expected: String?,
            observed: String?,
        ): Slip? {
            if (expected.isNullOrEmpty() || observed.isNullOrEmpty()) return null
            return when (kind) {
                "short_vowel" -> changed(expected, observed) ?: leftOut(expected, observed)
                "long_vowel", "vowel_length" -> changed(expected, observed)
                in CheckGroup.LETTERS.classes -> changed(expected, observed)
                else -> null
            }
        }

        /** Whether a saved [sign] is one [of] gives: a file is not trusted to hold text the app would show as is. */
        fun isSign(sign: String): Boolean = sign.length == 1 && (sign[0] in LETTERS || sign[0] in SIGNS.values)

        private fun changed(
            expected: String,
            observed: String,
        ): Slip? {
            val changes = expected.zip(observed).filter { (wanted, heard) -> wanted != heard }
            if (expected.length != observed.length || changes.size != 1) return null
            val (wanted, heard) = changes.single().let { (wanted, heard) -> sign(wanted) to sign(heard) }
            return if (wanted == null || heard == null) null else Slip(wanted, heard)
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
            return if (inside && short && rest) Slip(SIGNS.getValue(expected[at]).toString(), null) else null
        }

        private fun sign(phoneme: Char): String? = (phoneme.takeIf { it in LETTERS } ?: SIGNS[phoneme])?.toString()
    }
}

/** Names a vowel's sign for the apps' own words («الفتحة»…); `null` for a letter, which is shown as it is. */
fun vowelId(sign: String): String? = VOWELS[sign.singleOrNull()]

private val LETTERS = 'ء'..'ي'
private const val SHORT_VOWELS = "aiu"

/** The engine's vowels. The long ones take signs outside [LETTERS], so a long alif is never read as a letter. */
private val SIGNS =
    mapOf(
        'a' to '\u064E',
        'i' to '\u0650',
        'u' to '\u064F',
        'A' to '\u0670',
        'I' to '\u06E6',
        'U' to '\u06E5',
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
