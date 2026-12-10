package com.haithamassoli.mathani.ui.app

import com.haithamassoli.mathani.data.bookmarks.BookmarkRepository
import com.haithamassoli.mathani.data.history.ReadingHistoryRepository
import com.haithamassoli.mathani.data.mushaf.MushafRepository
import com.haithamassoli.mathani.data.pack.DataPack
import com.haithamassoli.mathani.data.pack.DataPackFiles
import com.haithamassoli.mathani.data.settings.SettingsRepository
import com.haithamassoli.mathani.data.study.StudyRepository
import com.haithamassoli.mathani.ui.index.IndexViewModel
import com.haithamassoli.mathani.ui.reader.ReaderViewModel
import com.haithamassoli.mathani.ui.settings.SettingsViewModel
import com.haithamassoli.mathani.ui.testing.FakeBookmarkRepository
import com.haithamassoli.mathani.ui.testing.FakeDataPack
import com.haithamassoli.mathani.ui.testing.FakeDataPackFiles
import com.haithamassoli.mathani.ui.testing.FakeMushafRepository
import com.haithamassoli.mathani.ui.testing.FakeReadingHistoryRepository
import com.haithamassoli.mathani.ui.testing.FakeSettingsRepository
import com.haithamassoli.mathani.ui.testing.FakeStudyRepository
import com.haithamassoli.mathani.ui.testing.MainDispatcherTest
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertNotNull

/**
 * Checks that every view model of [uiModule] can be created once the data module's bindings exist. The fakes
 * stand in for every binding of the data module, so view models of other features resolve here too.
 */
internal class UiModuleTest : MainDispatcherTest() {
    private val koin =
        koinApplication {
            modules(
                module {
                    single<BookmarkRepository> { FakeBookmarkRepository() }
                    single<ReadingHistoryRepository> { FakeReadingHistoryRepository() }
                    single<SettingsRepository> { FakeSettingsRepository() }
                    single<MushafRepository> { FakeMushafRepository() }
                    single<StudyRepository> { FakeStudyRepository() }
                    single<DataPack> { FakeDataPack() }
                    single<DataPackFiles> { FakeDataPackFiles() }
                },
                uiModule,
            )
        }.koin

    @Test
    fun createsEveryViewModel() {
        assertNotNull(koin.get<AppViewModel>())
        assertNotNull(koin.get<SettingsViewModel>())
        assertNotNull(koin.get<IndexViewModel>())
        assertNotNull(koin.get<ReaderViewModel> { parametersOf(10) })
    }
}
