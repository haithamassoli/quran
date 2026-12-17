package com.haithamassoli.aywabayan.ui.app

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.ui.index.indexModule
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.listening.SurahArtworks
import com.haithamassoli.aywabayan.ui.reader.readerModule
import com.haithamassoli.aywabayan.ui.search.searchModule
import com.haithamassoli.aywabayan.ui.settings.SettingsViewModel
import com.haithamassoli.aywabayan.ui.study.studyModule
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** View models and UI-level singletons. Needs the repositories of the data module. */
val uiModule: Module =
    module {
        includes(readerModule, indexModule, searchModule, studyModule)
        single { ListeningController(get()) }
        single { SurahArtworks(get(), get(), get()) }
        single<Logger> { Logger.withTag("AyWaBayan") }
        viewModelOf(::AppViewModel)
        viewModelOf(::SettingsViewModel)
    }
