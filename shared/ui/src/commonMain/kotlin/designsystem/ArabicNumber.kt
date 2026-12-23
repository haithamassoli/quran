package com.haithamassoli.aywabayan.ui.designsystem

import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits

/** A number written with ASCII digits and a dot, as the reader reads it: `1.5` is «١٫٥». */
internal fun String.arabicNumber() = withArabicIndicDigits().replace('.', ARABIC_DECIMAL_SEPARATOR)

private const val ARABIC_DECIMAL_SEPARATOR = '٫'
