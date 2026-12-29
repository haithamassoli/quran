package com.haithamassoli.aywabayan.ui.app

import com.haithamassoli.aywabayan.core.backup.Backup
import com.haithamassoli.aywabayan.core.backup.DownloadsBackup
import com.haithamassoli.aywabayan.data.backup.UserDataBackup
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkRepository
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import com.haithamassoli.aywabayan.data.history.ReadingHistoryRepository
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.data.pack.DataPack
import com.haithamassoli.aywabayan.data.pack.DataPackFiles
import com.haithamassoli.aywabayan.data.saved.SavedAyahRepository
import com.haithamassoli.aywabayan.data.search.SearchRepository
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.data.tafsirsearch.TafsirSearchRepository
import com.haithamassoli.aywabayan.data.wird.WirdRepository
import com.haithamassoli.aywabayan.ui.backup.BackupViewModel
import com.haithamassoli.aywabayan.ui.hifz.HifzSessionViewModel
import com.haithamassoli.aywabayan.ui.hifz.HifzViewModel
import com.haithamassoli.aywabayan.ui.index.IndexViewModel
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.listening.TestLibrary
import com.haithamassoli.aywabayan.ui.listening.TestPlayer
import com.haithamassoli.aywabayan.ui.progress.ProgressViewModel
import com.haithamassoli.aywabayan.ui.reader.ReaderViewModel
import com.haithamassoli.aywabayan.ui.search.SearchViewModel
import com.haithamassoli.aywabayan.ui.settings.SettingsViewModel
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository
import com.haithamassoli.aywabayan.ui.testing.FakeDataPack
import com.haithamassoli.aywabayan.ui.testing.FakeDataPackFiles
import com.haithamassoli.aywabayan.ui.testing.FakeHifzRepository
import com.haithamassoli.aywabayan.ui.testing.FakeMushafRepository
import com.haithamassoli.aywabayan.ui.testing.FakeReadingHistoryRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSavedAyahRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSearchRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import com.haithamassoli.aywabayan.ui.testing.FakeStudyRepository
import com.haithamassoli.aywabayan.ui.testing.FakeTafsirSearchRepository
import com.haithamassoli.aywabayan.ui.testing.FakeWirdRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.flow.flowOf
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
                    single<SavedAyahRepository> { FakeSavedAyahRepository() }
                    single<SettingsRepository> { FakeSettingsRepository() }
                    single<MushafRepository> { FakeMushafRepository() }
                    single<SearchRepository> { FakeSearchRepository() }
                    single<TafsirSearchRepository> { FakeTafsirSearchRepository() }
                    single<StudyRepository> { FakeStudyRepository() }
                    single<HifzRepository> { FakeHifzRepository() }
                    single<WirdRepository> { FakeWirdRepository() }
                    single<DataPack> { FakeDataPack() }
                    single<DataPackFiles> { FakeDataPackFiles() }
                    single<UserDataBackup> { NoBackup }
                },
                uiModule,
                // After uiModule, to replace its controller: the platform's player has no place in this test.
                module {
                    single { ListeningController(TestLibrary(), createPlayer = { TestPlayer() }) }
                },
            )
        }.koin

    @Test
    fun createsEveryViewModel() {
        assertNotNull(koin.get<AppViewModel>())
        assertNotNull(koin.get<SettingsViewModel>())
        assertNotNull(koin.get<IndexViewModel>())
        assertNotNull(koin.get<ReaderViewModel>())
        assertNotNull(koin.get<SearchViewModel>())
        assertNotNull(koin.get<BackupViewModel>())
        assertNotNull(koin.get<HifzViewModel>())
        assertNotNull(koin.get<HifzSessionViewModel>())
        assertNotNull(koin.get<ProgressViewModel>())
    }
}

private object NoBackup : UserDataBackup {
    override val canUndo = flowOf(false)

    override suspend fun forgetUndo() = Unit

    override suspend fun export() = error("Not exported in this test")

    override suspend fun restore(backup: Backup) = Unit

    override suspend fun missing(downloads: DownloadsBackup) = downloads

    override suspend fun undo() = Unit
}
