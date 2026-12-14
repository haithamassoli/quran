package com.haithamassoli.aywabayan.ui.designsystem.components

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.ui.designsystem.displayNumber

/** «البقرة: ٦٧»: the Ayah app names an ayah by its Arabic surah name and the selected digits for its ayah number. */
internal fun AyahKey.arabicReference(): String = "${surahInfo.nameArabic}: ${ayah.displayNumber()}"
