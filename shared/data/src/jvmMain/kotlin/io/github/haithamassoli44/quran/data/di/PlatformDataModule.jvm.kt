package io.github.haithamassoli44.quran.data.di

import androidx.room3.Room
import androidx.room3.RoomDatabase
import io.github.haithamassoli44.quran.data.db.DATABASE_FILE_NAME
import io.github.haithamassoli44.quran.data.db.QuranDatabase
import io.github.haithamassoli44.quran.data.settings.SETTINGS_FILE_NAME
import io.github.haithamassoli44.quran.data.settings.createSettingsDataStore
import org.koin.core.module.Module
import org.koin.dsl.module
import java.io.File

internal actual fun platformDataModule(): Module =
    module {
        single<RoomDatabase.Builder<QuranDatabase>> { quranDatabaseBuilder() }
        single { createSettingsDataStore { File(appDataDirectory(), SETTINGS_FILE_NAME).absolutePath } }
    }

internal fun quranDatabaseBuilder(): RoomDatabase.Builder<QuranDatabase> =
    Room.databaseBuilder<QuranDatabase>(name = File(appDataDirectory(), DATABASE_FILE_NAME).absolutePath)

/** `~/.quran`, created on first use. */
private fun appDataDirectory(): File = File(System.getProperty("user.home"), ".quran").apply { mkdirs() }
