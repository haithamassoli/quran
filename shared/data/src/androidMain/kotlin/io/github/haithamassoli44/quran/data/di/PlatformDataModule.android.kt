package io.github.haithamassoli44.quran.data.di

import android.content.Context
import androidx.room3.Room
import androidx.room3.RoomDatabase
import io.github.haithamassoli44.quran.data.db.DATABASE_FILE_NAME
import io.github.haithamassoli44.quran.data.db.QuranDatabase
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
    }

internal fun quranDatabaseBuilder(context: Context): RoomDatabase.Builder<QuranDatabase> {
    val appContext = context.applicationContext
    return Room.databaseBuilder<QuranDatabase>(
        context = appContext,
        name = appContext.getDatabasePath(DATABASE_FILE_NAME).absolutePath,
    )
}
