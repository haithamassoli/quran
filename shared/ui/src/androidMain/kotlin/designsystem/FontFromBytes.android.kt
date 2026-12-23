package com.haithamassoli.aywabayan.ui.designsystem

import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily
import java.io.File

/** Typeface maps the file at build time. Unlink it immediately, so no copy stays on disk. */
internal actual fun fontFromBytes(
    identity: String,
    bytes: ByteArray,
): FontFamily {
    val file = File.createTempFile(identity, ".ttf")
    return try {
        file.writeBytes(bytes)
        FontFamily(checkNotNull(Typeface.Builder(file).build()))
    } finally {
        file.delete()
    }
}
