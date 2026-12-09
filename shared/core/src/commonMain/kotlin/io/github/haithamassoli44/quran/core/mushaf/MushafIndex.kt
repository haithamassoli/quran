package io.github.haithamassoli44.quran.core.mushaf

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.RevelationPlace

/** A row of the surah index. */
data class SurahEntry(
    val number: Int,
    val nameArabic: String,
    /** Latin transliteration, e.g. `Al-Baqarah` (the `name_en` column of the pack). */
    val nameTransliterated: String,
    val ayahCount: Int,
    val revelationPlace: RevelationPlace,
    val startPage: Int,
    val endPage: Int,
    /** Glyph in `quran_titles.ttf` that spells «سورة <name>». */
    val titleCodePoint: Int,
)

data class JuzEntry(
    val number: Int,
    val title: String,
    val start: AyahKey,
    val startPage: Int,
)

/** A row of the quarters (الأرباع) index. */
data class QuarterEntry(
    /** `1..240`. */
    val number: Int,
    val juz: Int,
    /** `1..60`. */
    val hizb: Int,
    /** `1..4`. */
    val quarterInHizb: Int,
    val title: String,
    val start: AyahKey,
    val startPage: Int,
    /** Opening words of the quarter (uthmani script). */
    val startText: String,
)
