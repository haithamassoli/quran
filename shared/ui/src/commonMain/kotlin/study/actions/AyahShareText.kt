package io.github.haithamassoli44.quran.ui.study.actions

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.ui.designsystem.components.arabicReference

/**
 * The text shared from the ayah sheet: the ayah between ornate brackets, then «[البقرة: ٦٧]». The reference is
 * always Arabic because it cites Arabic text, whatever the UI language.
 */
internal fun ayahShareText(
    text: String,
    key: AyahKey,
): String = "﴿$text﴾ [${key.arabicReference()}]"
