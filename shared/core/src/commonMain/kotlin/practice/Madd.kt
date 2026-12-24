package com.haithamassoli.aywabayan.core.practice

import com.haithamassoli.aywabayan.core.AyahKey
import kotlin.math.roundToInt

/**
 * An elongation the reader cut short: which one, and about how many counts («حركات») it was [held]. [UNDER_TWO] stands
 * for anything shorter than two.
 *
 * Tilawa 2 compared the vowel with the reader's own natural madd, which is two counts by definition. Its tenths were
 * finer than that comparison, so only whole counts are kept, and the apps call them approximate. Tilawa 3 still notes a
 * madd cut short but gives no counts: only results saved before it have them.
 */
data class Madd(
    val rule: MaddRule,
    val held: Int,
) {
    companion object {
        const val UNDER_TWO = 1
        private const val NATURAL = 2

        /** «الٓمٓ» read on into «ٱللَّهُ»: the last letter may be 2 or 6 counts there, and Tilawa 2 knew only the 6. */
        private val JOINED_OPENING = AyahKey(3, 1)

        /**
         * `null` for a [rule] this version cannot name, and for a madd that was not too short: the note then says only
         * its kind. Saved notes are read through it too, since a file is not trusted. Give the [ayah] of a new one.
         */
        fun of(
            rule: String?,
            held: Double?,
            ayah: AyahKey? = null,
        ): Madd? {
            val known = MaddRule.entries.firstOrNull { it.id == rule }
            val length = held?.takeIf { it >= 0 }
            if (known == null || length == null || ayah == JOINED_OPENING) return null
            val counts = if (length < NATURAL) UNDER_TWO else length.roundToInt()
            return if (counts < known.least) Madd(known, counts) else null
        }
    }
}

/** The elongations Tilawa 2 measured, by its names, with the [least] counts of Hafs by the way of ash-Shatibiyyah. */
enum class MaddRule(
    val id: String,
    internal val least: Int,
) {
    /** «المدّ المتصل», a hamza after it in the same word: 4 or 5. */
    MUTTASIL("muttasil", least = 4),

    /** The same, stopped on its hamza: 4, 5 or 6. */
    MUTTASIL_STOPPED("muttasil_waqf", least = 4),

    /** «المدّ اللازم», a lasting sukun after it: always 6. */
    LAZIM("lazim", least = 6),

    /** «المدّ العارض للسكون», a sukun that only the stop brings: 2, 4 or 6. */
    ARID("aarid", least = 2),
}
