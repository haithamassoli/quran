package com.haithamassoli.aywabayan.data.di

import androidx.room3.RoomDatabase
import com.haithamassoli.aywabayan.data.account.AccountApi
import com.haithamassoli.aywabayan.data.account.AccountRepository
import com.haithamassoli.aywabayan.data.account.AccountServer
import com.haithamassoli.aywabayan.data.account.LibrarySyncStore
import com.haithamassoli.aywabayan.data.account.LocalAccountRepository
import com.haithamassoli.aywabayan.data.account.NoAccountRepository
import com.haithamassoli.aywabayan.data.account.PassageSyncStore
import com.haithamassoli.aywabayan.data.account.RecordSyncStore
import com.haithamassoli.aywabayan.data.annotations.RoomTafsirAnnotationRepository
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotationRepository
import com.haithamassoli.aywabayan.data.backup.LocalUserDataBackup
import com.haithamassoli.aywabayan.data.backup.UserDataBackup
import com.haithamassoli.aywabayan.data.backup.backupPlatform
import com.haithamassoli.aywabayan.data.backup.downloadsOn
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkRepository
import com.haithamassoli.aywabayan.data.bookmarks.RoomBookmarkRepository
import com.haithamassoli.aywabayan.data.db.AyWaBayanDatabase
import com.haithamassoli.aywabayan.data.db.buildAyWaBayanDatabase
import com.haithamassoli.aywabayan.data.hifz.DataStoreHifzRepository
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import com.haithamassoli.aywabayan.data.history.ReadingHistoryRepository
import com.haithamassoli.aywabayan.data.history.RoomReadingHistoryRepository
import com.haithamassoli.aywabayan.data.listening.DiskListeningLibrary
import com.haithamassoli.aywabayan.data.listening.ListeningLibrary
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.data.mushaf.SqliteMushafRepository
import com.haithamassoli.aywabayan.data.network.downloadClient
import com.haithamassoli.aywabayan.data.pack.BundledPackFiles
import com.haithamassoli.aywabayan.data.pack.DataPack
import com.haithamassoli.aywabayan.data.pack.DataPackFiles
import com.haithamassoli.aywabayan.data.pack.InstallingDataPack
import com.haithamassoli.aywabayan.data.pack.PackDatabase
import com.haithamassoli.aywabayan.data.pack.PackDatabases
import com.haithamassoli.aywabayan.data.radio.RadioLibrary
import com.haithamassoli.aywabayan.data.radio.StoredRadioLibrary
import com.haithamassoli.aywabayan.data.saved.RoomSavedAyahRepository
import com.haithamassoli.aywabayan.data.saved.SavedAyahRepository
import com.haithamassoli.aywabayan.data.search.SearchRepository
import com.haithamassoli.aywabayan.data.search.SqliteSearchRepository
import com.haithamassoli.aywabayan.data.settings.DataStoreSettingsRepository
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.data.study.DefaultDownloadedTafsirRepository
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirStorage
import com.haithamassoli.aywabayan.data.study.SqliteStudyRepository
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.data.study.TafsirFiles
import com.haithamassoli.aywabayan.data.study.platformTafsirFiles
import com.haithamassoli.aywabayan.data.tafsirsearch.IndexedTafsirSearchRepository
import com.haithamassoli.aywabayan.data.tafsirsearch.TafsirIndexFiles
import com.haithamassoli.aywabayan.data.tafsirsearch.TafsirSearchRepository
import com.haithamassoli.aywabayan.data.tafsirsearch.TafsirTexts
import com.haithamassoli.aywabayan.data.tafsirsearch.withoutFileErrors
import com.haithamassoli.aywabayan.data.wird.DataStoreWirdRepository
import com.haithamassoli.aywabayan.data.wird.WirdRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module

/**
 * Provides [BookmarkRepository], [ReadingHistoryRepository], [SettingsRepository], the [DataPack] with its
 * [DataPackFiles], and the [MushafRepository], [SearchRepository] and [StudyRepository] that read the pack
 * databases. The [TafsirSearchRepository] needs a [com.haithamassoli.aywabayan.data.tafsirsearch.TafsirSearchTexts] from
 * the app, which has them among its resources.
 *
 * On Android the Koin application must also provide an `android.content.Context`
 * (`androidContext(...)` from koin-android does that).
 */
val dataModule: Module =
    module {
        includes(platformDataModule())
        single<ListeningLibrary> { DiskListeningLibrary(get(), get(named(AUDIO_STORAGE_DIR))) }
        single<RadioLibrary> { StoredRadioLibrary(get()) }
        single<AyWaBayanDatabase> { get<RoomDatabase.Builder<AyWaBayanDatabase>>().buildAyWaBayanDatabase() }
        single<SavedAyahRepository> { RoomSavedAyahRepository(get<AyWaBayanDatabase>().savedAyahDao(), get()) }
        single<BookmarkRepository> { RoomBookmarkRepository(get<AyWaBayanDatabase>().bookmarkDao()) }
        single<TafsirAnnotationRepository> {
            RoomTafsirAnnotationRepository(get<AyWaBayanDatabase>().tafsirAnnotationDao(), get())
        }
        single<ReadingHistoryRepository> { RoomReadingHistoryRepository(get<AyWaBayanDatabase>().readingSessionDao()) }
        single<SettingsRepository> { DataStoreSettingsRepository(get(), device = get(named(DEVICE_SETTINGS))) }
        single<HifzRepository> { DataStoreHifzRepository(get()) }
        single<WirdRepository> { DataStoreWirdRepository(get()) }
        single<UserDataBackup> {
            LocalUserDataBackup(
                database = get(),
                settings = get(),
                pageOf = get<MushafRepository>()::pageOf,
                downloads = { downloadsOn(get(), get()) },
                directory = get(named(BACKUP_STORAGE_DIR)),
                platform = backupPlatform,
            )
        }

        // Without a server named by the app there is no account, and nothing asks for one.
        single<AccountRepository> {
            val server = getOrNull<AccountServer>()
            if (server == null) {
                NoAccountRepository
            } else {
                LocalAccountRepository(
                    api = AccountApi(server, lazy { downloadClient(ACCOUNT_TIMEOUT_MILLIS) }),
                    vault = get(),
                    device = get(named(DEVICE_SETTINGS)),
                    stores =
                        listOf(
                            LibrarySyncStore(get(), get<MushafRepository>()::pageOf),
                            PassageSyncStore(get()),
                            RecordSyncStore(get()),
                        ),
                    scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
                    eraseRest = {
                        get<UserDataBackup>().forgetUndo()
                        get<AyWaBayanDatabase>().backupDao().clearSessions()
                    },
                )
            }
        }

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
        single<SearchRepository> {
            val databases = get<PackDatabases>()
            SqliteSearchRepository(core = databases.core, coreSearch = databases.coreSearch)
        }
        single<StudyRepository> {
            val databases = get<PackDatabases>()
            SqliteStudyRepository(study = databases.study, core = databases.core)
        }

        // Downloaded tafsirs: each in its own .db file, installed from the platform's TafsirSource.
        single<TafsirFiles> { platformTafsirFiles() }
        single { DownloadedTafsirStorage(directory = get(named(TAFSIR_STORAGE_DIR)), files = get()) }
        single<DownloadedTafsirRepository> {
            DefaultDownloadedTafsirRepository(
                storage = get(),
                source = get(),
                files = get(),
                scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
                // Here too, for the search keeps its indexes in step only once it was opened: up to 46 MB would stay.
                onDeleted = { slug -> withoutFileErrors { get<TafsirIndexFiles>().delete(slug) } },
            )
        }

        // The search in the tafsirs. Its indexes outlive the screen that asked for them, so they are built in a scope
        // of their own.
        single { TafsirIndexFiles(directory = get(named(TAFSIR_INDEX_DIR))) }
        single<TafsirSearchRepository> {
            IndexedTafsirSearchRepository(
                texts =
                    TafsirTexts(
                        study = get<PackDatabases>().study,
                        studyPath = { get<InstallingDataPack>().databasePath(PackDatabase.STUDY) },
                        storage = get(),
                    ),
                files = get(),
                searchTexts = get(),
                bundledBooks = get<StudyRepository>()::tafsirBooks,
                downloads = get(),
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            )
        }
    }

private const val ACCOUNT_TIMEOUT_MILLIS = 30_000L

/** Private storage directories resolved lazily to avoid touching the file system at startup. */
internal const val AUDIO_STORAGE_DIR = "audioStorageDir"

internal const val TAFSIR_STORAGE_DIR = "tafsirStorageDir"

/** The private folder of the tafsirs' search indexes, which can be built again and stay out of backups. */
internal const val TAFSIR_INDEX_DIR = "tafsirIndexDir"

/** The private folder that keeps the data an import replaced, for its undo ([UserDataBackup]). */
internal const val BACKUP_STORAGE_DIR = "backupStorageDir"

/** The `DataStore<Preferences>` of what the reader allows on this device only, out of the system's backup. */
internal const val DEVICE_SETTINGS = "deviceSettings"

/**
 * Platform bindings: a `RoomDatabase.Builder<AyWaBayanDatabase>` and a `DataStore<Preferences>` that point at
 * the place where the platform keeps app-private files, plus the [com.haithamassoli.aywabayan.data.pack.BundledPack]
 * and [com.haithamassoli.aywabayan.data.pack.DatabaseStore] of the data pack, the folder for downloaded tafsirs
 * ([TAFSIR_STORAGE_DIR]) and for their indexes ([TAFSIR_INDEX_DIR]), the folder of the data an import replaced ([BACKUP_STORAGE_DIR]),
 * the store of [DEVICE_SETTINGS] and the [com.haithamassoli.aywabayan.data.study.TafsirSource] they are installed from.
 */
internal expect fun platformDataModule(): Module
