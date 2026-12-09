package io.github.haithamassoli44.quran.ui.study

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalLocale
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.toArabicIndicDigits

/** «البقرة: ٦٧»: the Ayah app names an ayah by its Arabic surah name and an Arabic-Indic ayah number. */
internal fun AyahKey.arabicReference(): String = "${surahInfo.nameArabic}: ${ayah.toArabicIndicDigits()}"

/**
 * How the study screens name [this] ayah in the UI language: [arabicReference] for Arabic, `Al-Baqarah: 67`
 * otherwise, so an English UI does not mix Arabic-Indic digits into Latin text.
 */
internal fun AyahKey.reference(arabic: Boolean): String =
    if (arabic) arabicReference() else "${surahInfo.nameTransliterated}: $ayah"

/**
 * The text shared from the ayah sheet: the ayah between ornate brackets, then «[البقرة: ٦٧]». The reference is
 * always Arabic because it cites Arabic text, whatever the UI language.
 */
internal fun ayahShareText(
    text: String,
    key: AyahKey,
): String = "﴿$text﴾ [${key.arabicReference()}]"

/** [count] with the digits of the UI language (Arabic-Indic in Arabic). */
internal fun formatCount(
    count: Int,
    arabic: Boolean,
): String = if (arabic) count.toArabicIndicDigits() else count.toString()

/**
 * Whether the UI is in Arabic. Compose resources pick `values-ar` from the same locale, so numbers formatted
 * with this match the language of the surrounding strings.
 */
@Composable
@ReadOnlyComposable
internal fun isArabicUi(): Boolean = LocalLocale.current.language == "ar"
