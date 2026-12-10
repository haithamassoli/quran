package com.haithamassoli.aywabayan.ui.study.actions

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference

/**
 * The text shared from the ayah sheet: the ayah between ornate brackets, then «[البقرة: ٦٧]». The reference is
 * always Arabic because it cites Arabic text, whatever the UI language.
 */
internal fun ayahShareText(
    text: String,
    key: AyahKey,
): String = "﴿$text﴾ [${key.arabicReference()}]"
