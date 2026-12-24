package com.haithamassoli.aywabayan.core.text

/**
 * Folds Arabic text to a canonical, unvocalised form so that text typed on an ordinary keyboard matches
 * fully vocalised (Uthmani or Imla'i) text.
 *
 * The result is meant for comparison and indexing only, never for display.
 */
object ArabicNormalizer {
    private const val ALEF = 'ا'
    private const val YEH = 'ي'
    private const val HEH = 'ه'
    private const val KAF = 'ك'

    /**
     * Returns [text] with:
     * - tashkeel, tatweel and Quranic annotation marks removed,
     * - the alef variants `أ إ آ ٱ` unified to `ا`,
     * - `ى` (alef maqsura) and the Persian yeh unified to `ي`,
     * - `ة` (teh marbuta) unified to `ه`,
     * - the Persian keheh unified to `ك`,
     * - invisible formatting characters removed and whitespace collapsed and trimmed.
     *
     * Characters outside the Arabic block are kept as they are.
     */
    fun normalize(text: String): String {
        val out = StringBuilder(text.length)
        var pendingSpace = false
        for (ch in text) {
            if (isMark(ch)) continue
            if (ch.isWhitespace()) {
                pendingSpace = out.isNotEmpty()
                continue
            }
            if (pendingSpace) {
                out.append(' ')
                pendingSpace = false
            }
            out.append(fold(ch))
        }
        return out.toString()
    }

    /** Whether [ch] is an Arabic letter or digit, i.e. whether a query containing it should be matched as Arabic. */
    fun isArabic(ch: Char): Boolean = ch in '؀'..'ۿ' || ch in 'ݐ'..'ݿ' || ch in 'ࢠ'..'ࣿ'

    /** The letter every spelling of [ch] is compared as; [ch] itself when it has one spelling. */
    internal fun fold(ch: Char): Char =
        when (ch) {
            // آ أ إ ٱ
            'آ', 'أ', 'إ', 'ٱ' -> ALEF

            // ى (alef maqsura), ی (Persian yeh)
            'ى', 'ی' -> YEH

            // ة
            'ة' -> HEH

            // ک (Persian keheh)
            'ک' -> KAF

            else -> ch
        }

    /** Whether [ch] is written on or between letters without being one: tashkeel, tatweel, invisible controls. */
    internal fun isMark(ch: Char): Boolean =
        when (ch) {
            // Tatweel (kashida).
            'ـ' -> true

            // Honorific and Quranic signs placed above or below a letter.
            in 'ؐ'..'ؚ' -> true

            // Tashkeel: tanween, fatha, damma, kasra, shadda, sukun and the extended vowel signs.
            in 'ً'..'ٟ' -> true

            // Superscript (dagger) alef.
            'ٰ' -> true

            // Quranic annotation: small high ligatures, pause marks, end of ayah, rub el hizb, sajdah.
            in 'ۖ'..'ۭ' -> true

            // Arabic Extended-A Quranic marks.
            in '࣓'..'ࣿ' -> true

            // Zero-width characters, bidirectional controls and the byte order mark. Escaped: written out, they
            // are invisible in an editor and a stray BOM breaks tools that read the file.
            in '\u200B'..'\u200F', in '\u202A'..'\u202E', in '\u2066'..'\u2069', '\uFEFF' -> true

            else -> false
        }
}
