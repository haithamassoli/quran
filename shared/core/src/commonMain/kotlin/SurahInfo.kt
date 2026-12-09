package io.github.haithamassoli44.quran.core

/** Static metadata of one surah. */
data class SurahInfo(
    /** 1-based position in the mushaf, `1..114`. */
    val number: Int,
    /** Arabic name without tashkeel, e.g. `البقرة`. */
    val nameArabic: String,
    /** Latin transliteration of the name, e.g. `Al-Baqarah`. */
    val nameTransliterated: String,
    /** English meaning of the name, e.g. `The Cow`. */
    val nameEnglish: String,
    /** Number of ayahs (Kufan count, as used by the Hafs mushaf). */
    val ayahCount: Int,
    val revelationPlace: RevelationPlace,
)
