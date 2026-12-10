package com.haithamassoli.aywabayan.ui.pack

import android.content.Context
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.haithamassoli.aywabayan.data.pack.PackFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.module.Module
import org.koin.dsl.module
import java.io.File

internal actual fun platformPackModule(): Module =
    module {
        single<PackFontLoader> { FileFontLoader(directory = File(get<Context>().cacheDir, "pack-fonts")) }
        single<MemoryPressure> { ComponentMemoryPressure(context = get()) }
    }

/**
 * Android's [Font] cannot read bytes, only a file, an asset or a resource. The pack is read through
 * `DataPackFiles` (it may live outside the APK one day), so the bytes are written to [directory] first.
 * The cache directory is fine: the OS may clear it, and the font is then written again.
 */
private class FileFontLoader(
    private val directory: File,
) : PackFontLoader {
    override suspend fun load(
        font: PackFont,
        bytes: ByteArray,
    ): FontFamily =
        withContext(Dispatchers.IO) {
            directory.mkdirs()
            val file = File(directory, font.fileName)
            if (file.length() != bytes.size.toLong()) {
                // Write next to the target and rename, so a half-written file is never read as a font.
                val partial = File(directory, "${font.fileName}.partial")
                partial.writeBytes(bytes)
                check(partial.renameTo(file)) { "Could not move ${partial.path} to ${file.path}" }
            }
            FontFamily(Font(file))
        }
}
