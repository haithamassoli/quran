package com.haithamassoli.aywabayan.ui.app

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.ui.account.AccountViewModel
import com.haithamassoli.aywabayan.ui.account.SignInReturns
import com.haithamassoli.aywabayan.ui.backup.BackupViewModel
import com.haithamassoli.aywabayan.ui.downloads.DownloadsViewModel
import com.haithamassoli.aywabayan.ui.hifz.HifzSessionViewModel
import com.haithamassoli.aywabayan.ui.hifz.HifzViewModel
import com.haithamassoli.aywabayan.ui.index.indexModule
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.listening.ListeningWidgets
import com.haithamassoli.aywabayan.ui.listening.PlaybackTurn
import com.haithamassoli.aywabayan.ui.listening.SurahArtworks
import com.haithamassoli.aywabayan.ui.listening.widgetCover
import com.haithamassoli.aywabayan.ui.listening.widgetSink
import com.haithamassoli.aywabayan.ui.progress.ProgressViewModel
import com.haithamassoli.aywabayan.ui.progress.ReportViewModel
import com.haithamassoli.aywabayan.ui.radio.RadioController
import com.haithamassoli.aywabayan.ui.reader.readerModule
import com.haithamassoli.aywabayan.ui.search.searchModule
import com.haithamassoli.aywabayan.ui.settings.ReviewMoments
import com.haithamassoli.aywabayan.ui.settings.SettingsViewModel
import com.haithamassoli.aywabayan.ui.similar.SimilarTables
import com.haithamassoli.aywabayan.ui.study.studyModule
import com.haithamassoli.aywabayan.ui.widgets.ReadingWidgets
import com.haithamassoli.aywabayan.ui.wird.WirdCenter
import com.haithamassoli.aywabayan.ui.wird.WirdCounter
import com.haithamassoli.aywabayan.ui.wird.WirdViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** View models and UI-level singletons. Needs the repositories of the data module. */
val uiModule: Module =
    module {
        includes(readerModule, indexModule, searchModule, studyModule)
        single {
            ListeningController(get(), turn = get()).also { controller ->
                // From the controller's first state on: a widget learns of a recitation however it started.
                widgetSink()?.let { ListeningWidgets(controller, it, get<SurahArtworks>()::widgetCover) }
            }
        }
        single { PlaybackTurn() }
        single { RadioController(get(), get()) }
        single { SurahArtworks(get(), get(), get()) }
        // Created only where the platform registered its widgets (ReadingWidgetsEffect).
        single { ReadingWidgets(get(), get(), get(), get(), get(), get()) }
        // The notification's actions and the widget reach it in a process that may have no screen.
        single { WirdCenter(get(), getOrNull(), get()) }
        single { WirdCounter(get(), get()) }
        single {
            val turn = get<PlaybackTurn>()
            ReviewMoments(get<SettingsRepository>(), get(), { turn.sounding })
        }
        single<Logger> { Logger.withTag("AyWaBayan") }
        single { SimilarTables(get()) }
        // Out of the screen that began the sign-in: the browser may come back to a new process.
        single { SignInReturns(get(), get()) }
        viewModelOf(::AppViewModel)
        viewModelOf(::HifzViewModel)
        viewModelOf(::HifzSessionViewModel)
        viewModelOf(::WirdViewModel)
        viewModelOf(::ProgressViewModel)
        viewModelOf(::ReportViewModel)
        viewModelOf(::SettingsViewModel)
        viewModelOf(::AccountViewModel)
        viewModelOf(::DownloadsViewModel)
        viewModelOf(::BackupViewModel)
    }
