package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font

/** Skia identifies a font by name, so both page and palette are part of the identity. */
internal actual fun tajweedFont(
    identity: String,
    bytes: ByteArray,
): FontFamily = FontFamily(Font(identity = identity, data = bytes))
