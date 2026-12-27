@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.SurahInfo as CoreSurahInfo
import com.haithamassoli.aywabayan.core.search.searchSurahs as coreSearchSurahs

/** Static metadata of one surah. */
@JsExport
@JsName("SurahInfo")
class JsSurahInfo internal constructor(
    /** 1-based position in the mushaf, `1..114`. */
    val number: Int,
    /** Arabic name without tashkeel. */
    val nameArabic: String,
    /** Number of ayahs in the surah. */
    val ayahCount: Int,
    /** `"makkah"` or `"madinah"`. */
    val revelationPlace: String,
)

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

private fun CoreSurahInfo.toJs(): JsSurahInfo =
    JsSurahInfo(
        number = number,
        nameArabic = nameArabic,
        ayahCount = ayahCount,
        revelationPlace = revelationPlace.id,
    )
