package com.haithamassoli.mathani.data.di

import androidx.room3.RoomDatabase
import com.haithamassoli.mathani.data.bookmarks.BookmarkRepository
import com.haithamassoli.mathani.data.bookmarks.RoomBookmarkRepository
import com.haithamassoli.mathani.data.db.MathaniDatabase
import com.haithamassoli.mathani.data.db.buildMathaniDatabase
import com.haithamassoli.mathani.data.history.ReadingHistoryRepository
import com.haithamassoli.mathani.data.history.RoomReadingHistoryRepository
import com.haithamassoli.mathani.data.mushaf.MushafRepository
import com.haithamassoli.mathani.data.mushaf.SqliteMushafRepository
import com.haithamassoli.mathani.data.pack.BundledPackFiles
import com.haithamassoli.mathani.data.pack.DataPack
import com.haithamassoli.mathani.data.pack.DataPackFiles
import com.haithamassoli.mathani.data.pack.InstallingDataPack
import com.haithamassoli.mathani.data.pack.PackDatabases
import com.haithamassoli.mathani.data.settings.DataStoreSettingsRepository
import com.haithamassoli.mathani.data.settings.SettingsRepository
import com.haithamassoli.mathani.data.study.SqliteStudyRepository
import com.haithamassoli.mathani.data.study.StudyRepository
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
        single<MathaniDatabase> { get<RoomDatabase.Builder<MathaniDatabase>>().buildMathaniDatabase() }
        single { get<MathaniDatabase>().bookmarkDao() }
        single<BookmarkRepository> { RoomBookmarkRepository(dao = get()) }
        single { get<MathaniDatabase>().readingSessionDao() }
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
 * Platform bindings: a `RoomDatabase.Builder<MathaniDatabase>` and a `DataStore<Preferences>` that point at
 * the place where the platform keeps app-private files, plus the [com.haithamassoli.mathani.data.pack.BundledPack]
 * and [com.haithamassoli.mathani.data.pack.DatabaseStore] of the data pack.
 */
internal expect fun platformDataModule(): Module
