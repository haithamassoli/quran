package io.github.haithamassoli44.quran.ui.di

import co.touchlab.kermit.Logger
import io.github.haithamassoli44.quran.ui.AppViewModel
import io.github.haithamassoli44.quran.ui.index.indexModule
import io.github.haithamassoli44.quran.ui.reader.readerModule
import io.github.haithamassoli44.quran.ui.settings.SettingsViewModel
import io.github.haithamassoli44.quran.ui.study.studyModule
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** View models and UI-level singletons. Needs the repositories of the data module. */
val uiModule: Module =
    module {
        includes(readerModule, indexModule, studyModule)
        single<Logger> { Logger.withTag("Quran") }
        viewModelOf(::AppViewModel)
        viewModelOf(::SettingsViewModel)
    }
