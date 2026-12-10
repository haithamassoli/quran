package com.haithamassoli.mathani.ui.app

import co.touchlab.kermit.Logger
import com.haithamassoli.mathani.ui.index.indexModule
import com.haithamassoli.mathani.ui.reader.readerModule
import com.haithamassoli.mathani.ui.settings.SettingsViewModel
import com.haithamassoli.mathani.ui.study.studyModule
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** View models and UI-level singletons. Needs the repositories of the data module. */
val uiModule: Module =
    module {
        includes(readerModule, indexModule, studyModule)
        single<Logger> { Logger.withTag("Mathani") }
        viewModelOf(::AppViewModel)
        viewModelOf(::SettingsViewModel)
    }
