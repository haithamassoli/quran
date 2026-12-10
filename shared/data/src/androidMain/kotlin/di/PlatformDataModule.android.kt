package com.haithamassoli.mathani.data.di

import android.content.Context
import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.haithamassoli.mathani.data.db.DATABASE_FILE_NAME
import com.haithamassoli.mathani.data.db.MathaniDatabase
import com.haithamassoli.mathani.data.pack.AssetPack
import com.haithamassoli.mathani.data.pack.BundledPack
import com.haithamassoli.mathani.data.pack.DatabaseStore
import com.haithamassoli.mathani.data.pack.FileDatabaseStore
import com.haithamassoli.mathani.data.settings.SETTINGS_FILE_NAME
import com.haithamassoli.mathani.data.settings.createSettingsDataStore
import org.koin.core.module.Module
import org.koin.dsl.module

internal actual fun platformDataModule(): Module =
    module {
        single<RoomDatabase.Builder<MathaniDatabase>> { mathaniDatabaseBuilder(context = get()) }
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

internal fun mathaniDatabaseBuilder(context: Context): RoomDatabase.Builder<MathaniDatabase> {
    val appContext = context.applicationContext
    return Room.databaseBuilder<MathaniDatabase>(
        context = appContext,
        name = appContext.getDatabasePath(DATABASE_FILE_NAME).absolutePath,
    )
}

private const val INSTALLED_PACK_DIRECTORY = "quran-data"
