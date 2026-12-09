package io.github.haithamassoli44.quran.core.mushaf

import io.github.haithamassoli44.quran.core.AyahKey

/**
 * One word of the Quran, `surah:ayah:word`, with a 1-based [word] number inside its ayah.
 *
 * Al-Baqarah 2:1 is special: words 1..4 are the basmala printed at the start of the surah and «الم» is word 5.
 */
data class WordRef(
    val ayah: AyahKey,
    val word: Int,
) {
    init {
        require(word >= 1) { "Word numbers are 1-based: $word" }
    }

    override fun toString(): String = "$ayah:$word"
}
