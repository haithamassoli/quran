package io.github.haithamassoli44.quran.ui.di

import co.touchlab.kermit.Logger
import io.github.haithamassoli44.quran.ui.AppViewModel
import io.github.haithamassoli44.quran.ui.settings.SettingsViewModel
import io.github.haithamassoli44.quran.ui.surahdetail.SurahDetailViewModel
import io.github.haithamassoli44.quran.ui.surahlist.SurahListViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** View models and UI-level singletons. Needs the repositories of the data module. */
val uiModule: Module =
    module {
        single<Logger> { Logger.withTag("Quran") }
        viewModelOf(::AppViewModel)
        viewModelOf(::SurahListViewModel)
        viewModelOf(::SettingsViewModel)
        viewModel { parameters ->
            SurahDetailViewModel(surahNumber = parameters.get(), bookmarkRepository = get(), logger = get())
        }
    }
