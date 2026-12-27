package com.haithamassoli.aywabayan.ui.designsystem

import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily
import java.io.File

internal actual fun fontFromBytes(
    identity: String,
    bytes: ByteArray,
): FontFamily = FontFamily(typefaceFromBytes(identity, bytes))

/** Typeface maps the file at build time. Unlink it immediately, so no copy stays on disk. */
internal fun typefaceFromBytes(
    identity: String,
    bytes: ByteArray,
): Typeface {
    val file = File.createTempFile(identity, ".ttf")
    return try {
        file.writeBytes(bytes)
        checkNotNull(Typeface.Builder(file).build())
    } finally {
        file.delete()
    }
}
