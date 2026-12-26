package com.haithamassoli.aywabayan.core.hifz

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs

// The place of an ayah in the list of all of them. In a file without serializable classes: the similar ayahs of the web
// app need it, and would bring the JSON library with the tests.

internal val AllAyahs: List<AyahKey> by lazy {
    Surahs.all.flatMap { surah -> (1..surah.ayahCount).map { AyahKey(surah.number, it) } }
}

private val SurahStarts: List<Int> by lazy { Surahs.all.runningFold(0) { sum, surah -> sum + surah.ayahCount } }

/** The place of an ayah in the list of all of them. */
fun ayahIndex(
    surah: Int,
    ayah: Int,
): Int = SurahStarts[surah - 1] + ayah - 1

internal val AyahKey.index: Int get() = ayahIndex(surah, ayah)

/** The ayah at [index] of the list of all of them. */
fun ayahAt(index: Int): AyahKey = AllAyahs[index]
