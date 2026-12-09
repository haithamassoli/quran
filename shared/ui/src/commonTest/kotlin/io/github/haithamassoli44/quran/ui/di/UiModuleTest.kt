package io.github.haithamassoli44.quran.ui.di

import io.github.haithamassoli44.quran.data.bookmarks.BookmarkRepository
import io.github.haithamassoli44.quran.data.history.ReadingHistoryRepository
import io.github.haithamassoli44.quran.data.mushaf.MushafRepository
import io.github.haithamassoli44.quran.data.pack.DataPack
import io.github.haithamassoli44.quran.data.pack.DataPackFiles
import io.github.haithamassoli44.quran.data.settings.SettingsRepository
import io.github.haithamassoli44.quran.data.study.StudyRepository
import io.github.haithamassoli44.quran.ui.AppViewModel
import io.github.haithamassoli44.quran.ui.index.IndexViewModel
import io.github.haithamassoli44.quran.ui.reader.ReaderViewModel
import io.github.haithamassoli44.quran.ui.settings.SettingsViewModel
import io.github.haithamassoli44.quran.ui.testing.FakeBookmarkRepository
import io.github.haithamassoli44.quran.ui.testing.FakeDataPack
import io.github.haithamassoli44.quran.ui.testing.FakeDataPackFiles
import io.github.haithamassoli44.quran.ui.testing.FakeMushafRepository
import io.github.haithamassoli44.quran.ui.testing.FakeReadingHistoryRepository
import io.github.haithamassoli44.quran.ui.testing.FakeSettingsRepository
import io.github.haithamassoli44.quran.ui.testing.FakeStudyRepository
import io.github.haithamassoli44.quran.ui.testing.MainDispatcherTest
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
