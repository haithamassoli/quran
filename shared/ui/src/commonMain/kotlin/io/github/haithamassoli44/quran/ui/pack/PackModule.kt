package io.github.haithamassoli44.quran.ui.pack

import org.koin.core.module.Module
import org.koin.dsl.module

/** The process-wide bitmap and font caches of the data pack. Needs the data module's `DataPackFiles`. */
internal val packModule: Module =
    module {
        includes(platformPackModule())
        single { PackImageCache(files = get()) }
        single { PackFontCache(files = get(), loader = get()) }
    }

/** Binds the platform's [PackFontLoader]. */
internal expect fun platformPackModule(): Module
