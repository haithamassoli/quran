package com.haithamassoli.aywabayan.ui.pack

import org.koin.core.module.Module
import org.koin.dsl.module

/** The process-wide bitmap and font caches of the data pack. Needs the data module's `DataPackFiles`. */
internal val packModule: Module =
    module {
        includes(platformPackModule())
        // Observed with the cache's creation, once per process: before the first page there is nothing to trim.
        single { PackImageCache(files = get()).also { cache -> get<MemoryPressure>().observe { cache.trim() } } }
        single { PackFontCache(files = get(), loader = get()) }
        single { StartupPrewarm(images = get(), fonts = get(), settings = get(), logger = get()) }
    }

/** Binds the platform's [PackFontLoader] and [MemoryPressure]. */
internal expect fun platformPackModule(): Module
