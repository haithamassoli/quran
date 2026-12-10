package com.haithamassoli.aywabayan.ui.designsystem.components

/**
 * Drops the rub' al-hizb sign (U+EA78 in the KFGQPC Hafs font) that opens some quarter texts; the badge of
 * the index and the title of a search result already say where the quarter is, as in the Ayah app.
 */
internal fun String.withoutQuranMarks(): String = replace(RUB_EL_HIZB_GLYPH, "").trim()

private const val RUB_EL_HIZB_GLYPH = ""
