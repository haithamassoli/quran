package com.haithamassoli.aywabayan.core

import com.haithamassoli.aywabayan.core.text.toSmallIntOrNull
import com.haithamassoli.aywabayan.core.text.withAsciiDigits

/**
 * Identifies one ayah as `surah:ayah`, e.g. `2:255`.
 *
 * An instance always points at an ayah that exists: constructing one with a surah outside `1..114` or an
 * ayah outside the surah's ayah count throws [IllegalArgumentException]. Use [of] or [parse] for untrusted
 * input.
 */
data class AyahKey(
    val surah: Int,
    val ayah: Int,
) : Comparable<AyahKey> {
    init {
        require(isValid(surah, ayah)) { "No such ayah: $surah:$ayah" }
    }

    /** The surah this ayah belongs to. */
    val surahInfo: SurahInfo get() = Surahs.all[surah - 1]

    /** The ayah after this one, continuing into the next surah; `null` after the last ayah of the mushaf. */
    fun next(): AyahKey? = of(surah, ayah + 1) ?: of(surah + 1, 1)

    /** The ayah before this one, continuing into the end of the previous surah; `null` before 1:1. */
    fun previous(): AyahKey? = of(surah, ayah - 1) ?: Surahs.ayahCount(surah - 1)?.let { of(surah - 1, it) }

    override fun compareTo(other: AyahKey): Int = compareValuesBy(this, other, AyahKey::surah, AyahKey::ayah)

    /** Formats the key as `surah:ayah` with ASCII digits; the inverse of [parse]. */
    override fun toString(): String = "$surah$SEPARATOR$ayah"

    companion object {
        private const val SEPARATOR = ':'

        /** Whether ayah [ayah] exists in surah [surah]. */
        fun isValid(
            surah: Int,
            ayah: Int,
        ): Boolean {
            val count = Surahs.ayahCount(surah) ?: return false
            return ayah in 1..count
        }

        /** The key for [surah]:[ayah], or `null` when there is no such ayah. */
        fun of(
            surah: Int,
            ayah: Int,
        ): AyahKey? = if (isValid(surah, ayah)) AyahKey(surah, ayah) else null

        /**
         * Parses `surah:ayah`. Surrounding whitespace and Arabic-Indic digits are accepted.
         *
         * Returns `null` when [text] is malformed or does not point at an existing ayah.
         */
        fun parse(text: String): AyahKey? {
            val parts = text.trim().withAsciiDigits().split(SEPARATOR)
            if (parts.size != 2) return null
            val surah = parts[0].toSmallIntOrNull() ?: return null
            val ayah = parts[1].toSmallIntOrNull() ?: return null
            return of(surah, ayah)
        }
    }
}
