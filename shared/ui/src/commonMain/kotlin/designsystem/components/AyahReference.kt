package com.haithamassoli.aywabayan.ui.designsystem.components

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits

/** «البقرة: ٦٧»: the Ayah app names an ayah by its Arabic surah name and an Arabic-Indic ayah number. */
internal fun AyahKey.arabicReference(): String = "${surahInfo.nameArabic}: ${ayah.toArabicIndicDigits()}"

/** «الأعراف: ٥٣-٥٥» for ayahs [first] to [last] of one surah, or [first]'s [arabicReference] when they are one. */
internal fun arabicRangeReference(
    first: AyahKey,
    last: AyahKey,
): String {
    require(first.surah == last.surah) { "A range lies in one surah: $first-$last" }
    return if (first ==
        last
    ) {
        first.arabicReference()
    } else {
        "${first.arabicReference()}-${last.ayah.toArabicIndicDigits()}"
    }
}
