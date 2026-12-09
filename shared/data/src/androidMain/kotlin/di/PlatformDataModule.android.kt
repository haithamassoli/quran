package io.github.haithamassoli44.quran.data.di

import android.content.Context
import androidx.room3.Room
import androidx.room3.RoomDatabase
import io.github.haithamassoli44.quran.data.db.DATABASE_FILE_NAME
import io.github.haithamassoli44.quran.data.db.QuranDatabase
import io.github.haithamassoli44.quran.data.pack.AssetPack
import io.github.haithamassoli44.quran.data.pack.BundledPack
import io.github.haithamassoli44.quran.data.pack.DatabaseStore
import io.github.haithamassoli44.quran.data.pack.FileDatabaseStore
import io.github.haithamassoli44.quran.data.settings.SETTINGS_FILE_NAME
import io.github.haithamassoli44.quran.data.settings.createSettingsDataStore
import org.koin.core.module.Module
import org.koin.dsl.module

internal actual fun platformDataModule(): Module =
    module {
        single<RoomDatabase.Builder<QuranDatabase>> { quranDatabaseBuilder(context = get()) }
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
    }

internal fun quranDatabaseBuilder(context: Context): RoomDatabase.Builder<QuranDatabase> {
    val appContext = context.applicationContext
    return Room.databaseBuilder<QuranDatabase>(
        context = appContext,
        name = appContext.getDatabasePath(DATABASE_FILE_NAME).absolutePath,
    )
}

private const val INSTALLED_PACK_DIRECTORY = "quran-data"
