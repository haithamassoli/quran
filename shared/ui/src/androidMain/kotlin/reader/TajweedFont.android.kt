package com.haithamassoli.aywabayan.ui.reader

import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily
import java.io.File

/** Typeface maps the file at build time. Unlink it immediately so only the verified original stays on disk. */
internal actual fun tajweedFont(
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
