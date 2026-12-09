@file:OptIn(ExperimentalJsExport::class)

package io.github.haithamassoli44.quran.core.js

import io.github.haithamassoli44.quran.core.Surahs
import io.github.haithamassoli44.quran.core.text.ArabicNormalizer
import io.github.haithamassoli44.quran.core.AyahKey as CoreAyahKey
import io.github.haithamassoli44.quran.core.SurahInfo as CoreSurahInfo
import io.github.haithamassoli44.quran.core.TOTAL_AYAHS as CORE_TOTAL_AYAHS
import io.github.haithamassoli44.quran.core.TOTAL_SURAHS as CORE_TOTAL_SURAHS
import io.github.haithamassoli44.quran.core.search.searchSurahs as coreSearchSurahs

// The JavaScript/TypeScript surface of the `@quran/core` package. It is a thin facade over the common API
// that only exposes plain JavaScript types: numbers, strings and arrays rather than Kotlin collections
// and enums.

/** Static metadata of one surah. */
@JsExport
@JsName("SurahInfo")
class JsSurahInfo internal constructor(
    /** 1-based position in the mushaf, `1..114`. */
    val number: Int,
    /** Arabic name without tashkeel. */
    val nameArabic: String,
    /** Latin transliteration of the name. */
    val nameTransliterated: String,
    /** English meaning of the name. */
    val nameEnglish: String,
    /** Number of ayahs in the surah. */
    val ayahCount: Int,
    /** `"makkah"` or `"madinah"`. */
    val revelationPlace: String,
)

/** Identifies one existing ayah as `surah:ayah`. */
@JsExport
@JsName("AyahKey")
class JsAyahKey internal constructor(
    val surah: Int,
    val ayah: Int,
) {
    /** Formats the key as `surah:ayah`, e.g. `2:255`. */
    override fun toString(): String = "$surah:$ayah"
}

/** Number of surahs in the Quran: 114. */
@JsExport
const val TOTAL_SURAHS: Int = CORE_TOTAL_SURAHS

/** Number of ayahs in the Quran: 6236. */
@JsExport
const val TOTAL_AYAHS: Int = CORE_TOTAL_AYAHS

private val surahs: List<JsSurahInfo> by lazy { Surahs.all.map { it.toJs() } }

/** All 114 surahs in mushaf order. Every call returns a new array. */
@JsExport
fun getSurahs(): Array<JsSurahInfo> = surahs.toTypedArray()

/** The surah with the given 1-based number, or `null` when it is outside `1..114`. */
@JsExport
fun getSurah(number: Int): JsSurahInfo? = surahs.getOrNull(number - 1)

/**
 * Finds surahs by number, Arabic name (tashkeel and spelling variants are ignored), transliterated name
 * or English meaning. A blank query returns every surah; the result is in mushaf order.
 */
@JsExport
fun searchSurahs(query: String): Array<JsSurahInfo> =
    coreSearchSurahs(query).map { surahs[it.number - 1] }.toTypedArray()

/** Strips tashkeel, tatweel and Quranic marks and unifies alef, yeh and teh marbuta variants. */
@JsExport
fun normalizeArabic(text: String): String = ArabicNormalizer.normalize(text)

/** Parses `surah:ayah`; `null` when the text is malformed or there is no such ayah. */
@JsExport
fun parseAyahKey(key: String): JsAyahKey? = CoreAyahKey.parse(key)?.let { JsAyahKey(it.surah, it.ayah) }

private fun CoreSurahInfo.toJs(): JsSurahInfo =
    JsSurahInfo(
        number = number,
        nameArabic = nameArabic,
        nameTransliterated = nameTransliterated,
        nameEnglish = nameEnglish,
        ayahCount = ayahCount,
        revelationPlace = revelationPlace.id,
    )
