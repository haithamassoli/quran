package com.haithamassoli.aywabayan.data.di

import android.content.Context
import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.haithamassoli.aywabayan.data.account.KeystoreVault
import com.haithamassoli.aywabayan.data.account.Vault
import com.haithamassoli.aywabayan.data.db.AyWaBayanDatabase
import com.haithamassoli.aywabayan.data.db.DATABASE_FILE_NAME
import com.haithamassoli.aywabayan.data.mushaf.TajweedFonts
import com.haithamassoli.aywabayan.data.pack.AssetPack
import com.haithamassoli.aywabayan.data.pack.BundledPack
import com.haithamassoli.aywabayan.data.pack.DatabaseStore
import com.haithamassoli.aywabayan.data.pack.FileDatabaseStore
import com.haithamassoli.aywabayan.data.pack.PackDatabases
import com.haithamassoli.aywabayan.data.pack.packAssets
import com.haithamassoli.aywabayan.data.settings.DEVICE_SETTINGS_FILE_NAME
import com.haithamassoli.aywabayan.data.settings.SETTINGS_FILE_NAME
import com.haithamassoli.aywabayan.data.settings.createSettingsDataStore
import com.haithamassoli.aywabayan.data.study.AssetTafsirSource
import com.haithamassoli.aywabayan.data.study.HostedTafsirSource
import com.haithamassoli.aywabayan.data.study.QuranpediaTafsirSource
import com.haithamassoli.aywabayan.data.study.TafsirSource
import com.haithamassoli.aywabayan.data.study.WahyTafsirSource
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module

internal actual fun platformDataModule(): Module =
    module {
        single<suspend () -> String>(named(AUDIO_STORAGE_DIR)) {
            val path = get<Context>().noBackupFilesDir.resolve("recitations").absolutePath
            suspend { path }
        }
        single {
            val context: Context = get()
            // The pages opened may go when the system wants room; the mushaf downloaded on purpose stays.
            TajweedFonts(context.cacheDir.absolutePath, downloads = {
                context.noBackupFilesDir.resolve(TAJWEED_DIRECTORY).absolutePath
            })
        }
        single<RoomDatabase.Builder<AyWaBayanDatabase>> { ayWaBayanDatabaseBuilder(context = get()) }
        single {
            val context: Context = get()
            createSettingsDataStore { context.filesDir.resolve("datastore/$SETTINGS_FILE_NAME").absolutePath }
        }
        single<Vault> { KeystoreVault(get(named(DEVICE_SETTINGS))) }
        single(named(DEVICE_SETTINGS)) {
            val context: Context = get()
            createSettingsDataStore { context.noBackupFilesDir.resolve(DEVICE_SETTINGS_FILE_NAME).absolutePath }
        }
        single { AssetPack(get<Context>()::packAssets) }
        single<BundledPack> { get<AssetPack>() }
        single<DatabaseStore> {
            val assetPack = get<AssetPack>()
            FileDatabaseStore(
                directory = get<Context>().noBackupFilesDir.resolve(INSTALLED_PACK_DIRECTORY),
                openBundled = assetPack::open,
            )
        }

        // Downloaded tafsirs go in noBackupFilesDir so they are not restored from an old cloud backup.
        single<suspend () -> String>(named(TAFSIR_STORAGE_DIR)) {
            val path = get<Context>().noBackupFilesDir.resolve(DOWNLOADED_TAFSIRS_DIRECTORY).absolutePath
            suspend { path }
        }
        single<suspend () -> String>(named(TAFSIR_INDEX_DIR)) {
            val path = get<Context>().noBackupFilesDir.resolve("tafsir-indexes").absolutePath
            suspend { path }
        }
        single<TafsirSource> {
            val bundled = AssetTafsirSource(get<Context>().assets)
            val others = HostedTafsirSource(bundled, WahyTafsirSource(bundled))
            QuranpediaTafsirSource(bundled, others, get<PackDatabases>().core)
        }
        // Next to the database and settings it can put back, so the system's backup keeps it with them.
        single<suspend () -> String>(named(BACKUP_STORAGE_DIR)) {
            val path = get<Context>().filesDir.resolve("backup").absolutePath
            suspend { path }
        }
    }

internal fun ayWaBayanDatabaseBuilder(context: Context): RoomDatabase.Builder<AyWaBayanDatabase> {
    val appContext = context.applicationContext
    return Room.databaseBuilder<AyWaBayanDatabase>(
        context = appContext,
        name = appContext.getDatabasePath(DATABASE_FILE_NAME).absolutePath,
    )
}

private const val INSTALLED_PACK_DIRECTORY = "quran-data"
private const val TAJWEED_DIRECTORY = "tajweed-fonts"
private const val DOWNLOADED_TAFSIRS_DIRECTORY = "downloaded-tafsirs"
