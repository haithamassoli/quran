@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.text.Diacritics

// The lighter vocalisations of the share page («التشكيل»), so that the web shares an ayah spelled exactly as the
// phones do. The Uthmani text and the full imla'i text need no function: they are the pack's own columns.

/**
 * The imla'i text of an ayah with only the vowels a reader may need («تشكيل جزئي»): every sukun and each short vowel
 * before the long letter that lengthens it are dropped. «وَادْخُلِي جَنَّتِي» becomes «وادخُلي جَنَّتي».
 */
@JsExport
fun partialDiacritics(imlaei: String): String = Diacritics.partial(imlaei)

/** The imla'i text of an ayah without its vowels, the shadda kept («بلا تشكيل»): «وادخلي جنّتي». */
@JsExport
fun withoutDiacritics(imlaei: String): String = Diacritics.none(imlaei)
