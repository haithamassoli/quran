package io.github.haithamassoli44.quran.ui.designsystem.components

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.text.toArabicIndicDigits

/** «البقرة: ٦٧»: the Ayah app names an ayah by its Arabic surah name and an Arabic-Indic ayah number. */
internal fun AyahKey.arabicReference(): String = "${surahInfo.nameArabic}: ${ayah.toArabicIndicDigits()}"

/**
 * How the study screens and bookmarks name [this] ayah in the UI language: [arabicReference] for Arabic, `Al-Baqarah: 67`
 * otherwise, so an English UI does not mix Arabic-Indic digits into Latin text.
 */
internal fun AyahKey.reference(arabic: Boolean): String =
    if (arabic) arabicReference() else "${surahInfo.nameTransliterated}: $ayah"
