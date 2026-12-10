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
    }

internal fun ayWaBayanDatabaseBuilder(context: Context): RoomDatabase.Builder<AyWaBayanDatabase> {
    val appContext = context.applicationContext
    return Room.databaseBuilder<AyWaBayanDatabase>(
        context = appContext,
        name = appContext.getDatabasePath(DATABASE_FILE_NAME).absolutePath,
    )
}

private const val INSTALLED_PACK_DIRECTORY = "quran-data"
