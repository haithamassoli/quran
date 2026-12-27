@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.text.ArabicNormalizer
import com.haithamassoli.aywabayan.core.TOTAL_AYAHS as CORE_TOTAL_AYAHS
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS as CORE_TOTAL_SURAHS

// The JavaScript/TypeScript surface of the `@aywabayan/core` package. It is a thin facade over the common API
// that only exposes plain JavaScript types: numbers, strings and arrays rather than Kotlin collections
// and enums.
//
// Every Kotlin file becomes a JavaScript module, and a feature of the web app downloads the ones it uses, each whole
// and with all that it imports. So a file here holds one topic, and this one the little that many features share.

/** Number of surahs in the Quran: 114. */
@JsExport
const val TOTAL_SURAHS: Int = CORE_TOTAL_SURAHS

/** Number of ayahs in the Quran: 6236. */
@JsExport
const val TOTAL_AYAHS: Int = CORE_TOTAL_AYAHS

/** Strips tashkeel, tatweel and Quranic marks and unifies alef, yeh and teh marbuta variants. */
@JsExport
fun normalizeArabic(text: String): String = ArabicNormalizer.normalize(text)
