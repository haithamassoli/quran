package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font

/** Skia identifies a font by its name: two fonts of one [identity] would be the same font. */
internal actual fun fontFromBytes(
    identity: String,
    bytes: ByteArray,
): FontFamily = FontFamily(Font(identity = identity, data = bytes))
