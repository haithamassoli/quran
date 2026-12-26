package com.haithamassoli.aywabayan.ui.designsystem

import com.haithamassoli.aywabayan.core.text.withArabicIndicDigits

/** A number written with ASCII digits and a dot, as the reader reads it: `1.5` is «١٫٥». */
internal fun String.arabicNumber() = withArabicIndicDigits().replace('.', ARABIC_DECIMAL_SEPARATOR)

/** [value] as the reader reads it, without the decimal of a whole number: `2.0` is «٢». */
internal fun decimalLabel(value: Double): String = value.toString().removeSuffix(".0").arabicNumber()

private const val ARABIC_DECIMAL_SEPARATOR = '٫'
