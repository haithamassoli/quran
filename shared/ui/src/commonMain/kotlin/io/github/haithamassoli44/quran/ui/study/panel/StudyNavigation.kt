package io.github.haithamassoli44.quran.ui.study.panel

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.Surahs

// Stepping through the mushaf in the study panel. Steps stop at the ends of the mushaf instead of wrapping.

/** The ayah after this one, continuing into the next surah; `null` after the last ayah of the mushaf. */
internal fun AyahKey.next(): AyahKey? = AyahKey.of(surah, ayah + 1) ?: AyahKey.of(surah + 1, 1)

/** The ayah before this one, continuing into the end of the previous surah; `null` before 1:1. */
internal fun AyahKey.previous(): AyahKey? =
    AyahKey.of(surah, ayah - 1) ?: Surahs.ayahCount(surah - 1)?.let { AyahKey.of(surah - 1, it) }
