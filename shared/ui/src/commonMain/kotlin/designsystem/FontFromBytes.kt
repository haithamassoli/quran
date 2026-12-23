package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.ui.text.font.FontFamily

/** The font in [bytes], for text drawn where no composition can load it. [identity] names it, one name per font. */
internal expect fun fontFromBytes(
    identity: String,
    bytes: ByteArray,
): FontFamily
