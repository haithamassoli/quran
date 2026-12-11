package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import org.koin.core.module.Module
import org.koin.dsl.module

internal actual fun platformPackModule(): Module =
    module {
        // Skia registers the typeface from memory under a stable identity, so no file is needed.
        single { PackFontLoader { font, bytes -> FontFamily(Font(identity = font.fileName, data = bytes)) } }
        single<MemoryPressure> { NotificationMemoryPressure() }
    }
