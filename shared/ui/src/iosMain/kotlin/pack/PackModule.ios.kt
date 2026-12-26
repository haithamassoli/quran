package com.haithamassoli.aywabayan.ui.pack

import com.haithamassoli.aywabayan.ui.designsystem.fontFromBytes
import org.koin.core.module.Module
import org.koin.dsl.module

internal actual fun platformPackModule(): Module =
    module {
        // Skia registers the typeface from memory under a stable identity, so no file is needed.
        single { PackFontLoader { font, bytes -> fontFromBytes(font.fileName, bytes) } }
        single<MemoryPressure> { NotificationMemoryPressure() }
    }
