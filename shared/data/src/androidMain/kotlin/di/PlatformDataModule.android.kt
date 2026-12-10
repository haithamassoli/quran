package com.haithamassoli.aywabayan.data.di

import android.content.Context
import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.haithamassoli.aywabayan.data.db.AyWaBayanDatabase
import com.haithamassoli.aywabayan.data.db.DATABASE_FILE_NAME
import com.haithamassoli.aywabayan.data.pack.AssetPack
import com.haithamassoli.aywabayan.data.pack.BundledPack
import com.haithamassoli.aywabayan.data.pack.DatabaseStore
import com.haithamassoli.aywabayan.data.pack.FileDatabaseStore
import com.haithamassoli.aywabayan.data.settings.SETTINGS_FILE_NAME
import com.haithamassoli.aywabayan.data.settings.createSettingsDataStore
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module

internal actual fun platformDataModule(): Module =
    module {
        single<RoomDatabase.Builder<AyWaBayanDatabase>> { ayWaBayanDatabaseBuilder(context = get()) }
        single {
            val context: Context = get()
            createSettingsDataStore { context.filesDir.resolve("datastore/$SETTINGS_FILE_NAME").absolutePath }
        }
        single { AssetPack(get<Context>().assets) }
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
            val dir = get<Context>().noBackupFilesDir.resolve(DOWNLOADED_TAFSIRS_DIRECTORY)
            val path: suspend () -> String = { dir.apply { mkdirs() }.absolutePath }
            path
        }
        // The source is bundled as APK assets under "downloadable-tafsirs/" (when the pack includes them).
        single<suspend () -> String>(named(TAFSIR_SOURCE_DIR)) {
            val context: Context = get()
            val dir = context.noBackupFilesDir.resolve(INSTALLED_PACK_DIRECTORY).resolve("downloadable-tafsirs")
            val path: suspend () -> String = { dir.absolutePath }
            path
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
private const val DOWNLOADED_TAFSIRS_DIRECTORY = "downloaded-tafsirs"
