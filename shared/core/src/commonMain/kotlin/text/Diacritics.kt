package com.haithamassoli.aywabayan.core.text

/**
 * The lighter vocalisations a reader can share an ayah in, made from its fully vocalised imla'i text
 * (`text_imlaei`, «وَادْخُلِي جَنَّتِي»). Uthmani text is not handled: its signs for the Quran's own spelling have
 * no lighter form a reader would recognise.
 */
object Diacritics {
    /**
     * Keeps the vowels a reader may need and drops those the spelling already gives: every sukun, and a short vowel
     * written before the long letter that lengthens it (a fatha before alef, a kasra before yeh, a damma before
     * waw). Shadda, the vowel that goes with it and tanween stay. «وَادْخُلِي جَنَّتِي» becomes «وادخُلي جَنَّتي».
     */
    fun partial(imlaei: String): String =
        buildString(imlaei.length) {
            imlaei.forEachIndexed { index, char ->
                val drop =
                    when (char) {
                        SUKUN -> true
                        FATHA, DAMMA, KASRA -> imlaei.isLengthened(index)
                        else -> false
                    }
                if (!drop) append(char)
            }
        }

    /** Drops every vowel sign and keeps the shadda, which changes how a word reads: «وادخلي جنّتي». */
    fun none(imlaei: String): String = imlaei.filterNot { it in VOWEL_SIGNS }

    /**
     * Whether the short vowel at [index] is followed by the long letter of the same sound, itself without a vowel.
     * A vowel that comes with a shadda is the shadda's and stays: «جَنَّ».
     */
    private fun String.isLengthened(index: Int): Boolean {
        val next = getOrNull(index + 1)
        val long =
            when (this[index]) {
                FATHA -> next == ALEF || next == ALEF_MAKSURA
                KASRA -> next == YEH
                else -> next == WAW
            }
        // A waw or yeh that carries a vowel of its own is a consonant: «وَيَوْمَ» keeps its fatha.
        val after = getOrNull(index + 2)
        val bare = after == null || after == SUKUN || (after !in VOWEL_SIGNS && after != SHADDA)
        return long && bare && getOrNull(index - 1) != SHADDA
    }

    private const val FATHATAN = 'ً'
    private const val KASRATAN = 'ٍ'
    private const val FATHA = 'َ'
    private const val DAMMA = 'ُ'
    private const val KASRA = 'ِ'
    private const val SHADDA = 'ّ'
    private const val SUKUN = 'ْ'
    private const val SUPERSCRIPT_ALEF = 'ٰ'
    private const val ALEF = 'ا'
    private const val ALEF_MAKSURA = 'ى'
    private const val YEH = 'ي'
    private const val WAW = 'و'

    /** The vowels, tanween, sukun and the dagger alef: what [none] drops. */
    private val VOWEL_SIGNS = (FATHATAN..KASRATAN).toSet() + setOf(FATHA, DAMMA, KASRA, SUKUN, SUPERSCRIPT_ALEF)
}
