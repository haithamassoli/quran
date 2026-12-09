package io.github.haithamassoli44.quran.data.di

import androidx.room3.RoomDatabase
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkRepository
import io.github.haithamassoli44.quran.data.bookmarks.RoomBookmarkRepository
import io.github.haithamassoli44.quran.data.db.QuranDatabase
import io.github.haithamassoli44.quran.data.db.buildQuranDatabase
import io.github.haithamassoli44.quran.data.history.ReadingHistoryRepository
import io.github.haithamassoli44.quran.data.history.RoomReadingHistoryRepository
import io.github.haithamassoli44.quran.data.mushaf.MushafRepository
import io.github.haithamassoli44.quran.data.mushaf.SqliteMushafRepository
import io.github.haithamassoli44.quran.data.pack.BundledPackFiles
import io.github.haithamassoli44.quran.data.pack.DataPack
import io.github.haithamassoli44.quran.data.pack.DataPackFiles
import io.github.haithamassoli44.quran.data.pack.InstallingDataPack
import io.github.haithamassoli44.quran.data.pack.PackDatabases
import io.github.haithamassoli44.quran.data.settings.DataStoreSettingsRepository
import io.github.haithamassoli44.quran.data.settings.SettingsRepository
import io.github.haithamassoli44.quran.data.study.SqliteStudyRepository
import io.github.haithamassoli44.quran.data.study.StudyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Provides [BookmarkRepository], [ReadingHistoryRepository], [SettingsRepository], the [DataPack] with its
 * [DataPackFiles], and the [MushafRepository] and [StudyRepository] that read the pack databases.
 *
 * On Android the Koin application must also provide an `android.content.Context`
 * (`androidContext(...)` from koin-android does that).
 */
val dataModule: Module =
    module {
        includes(platformDataModule())
        single<QuranDatabase> { get<RoomDatabase.Builder<QuranDatabase>>().buildQuranDatabase() }
        single { get<QuranDatabase>().bookmarkDao() }
        single<BookmarkRepository> { RoomBookmarkRepository(dao = get()) }
        single { get<QuranDatabase>().readingSessionDao() }
        single<ReadingHistoryRepository> { RoomReadingHistoryRepository(dao = get()) }
        single<SettingsRepository> { DataStoreSettingsRepository(dataStore = get()) }

        // The install outlives any screen that triggers it, so it runs in a scope of its own.
        single {
            InstallingDataPack(
                bundled = get(),
                store = get(),
                scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            )
        }
        single<DataPack> { get<InstallingDataPack>() }
        single<DataPackFiles> { BundledPackFiles(pack = get()) }
        single { PackDatabases(pack = get()) }
        single<MushafRepository> { SqliteMushafRepository(database = get<PackDatabases>().core) }
        single<StudyRepository> {
            val databases = get<PackDatabases>()
            SqliteStudyRepository(study = databases.study, core = databases.core)
        }
    }

/**
 * Platform bindings: a `RoomDatabase.Builder<QuranDatabase>` and a `DataStore<Preferences>` that point at
 * the place where the platform keeps app-private files, plus the [io.github.haithamassoli44.quran.data.pack.BundledPack]
 * and [io.github.haithamassoli44.quran.data.pack.DatabaseStore] of the data pack.
 */
internal expect fun platformDataModule(): Module
