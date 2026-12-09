package io.github.haithamassoli44.quran.data.di

import androidx.room3.Room
import androidx.room3.RoomDatabase
import io.github.haithamassoli44.quran.data.db.DATABASE_FILE_NAME
import io.github.haithamassoli44.quran.data.db.QuranDatabase
import io.github.haithamassoli44.quran.data.pack.BundledPack
import io.github.haithamassoli44.quran.data.pack.DatabaseStore
import io.github.haithamassoli44.quran.data.pack.DirectoryPack
import io.github.haithamassoli44.quran.data.settings.SETTINGS_FILE_NAME
import io.github.haithamassoli44.quran.data.settings.createSettingsDataStore
import org.koin.core.module.Module
import org.koin.dsl.module
import java.io.File

internal actual fun platformDataModule(): Module =
    module {
        single<RoomDatabase.Builder<QuranDatabase>> { quranDatabaseBuilder() }
        single { createSettingsDataStore { File(appDataDirectory(), SETTINGS_FILE_NAME).absolutePath } }
        // QURAN_PACK_DIR (system property or environment variable) names the pack; otherwise ~/.quran/quran-data.
        single { DirectoryPack(DirectoryPack.configuredDirectory() ?: File(appDataDirectory(), "quran-data")) }
        single<BundledPack> { get<DirectoryPack>() }
        single<DatabaseStore> { get<DirectoryPack>() }
    }

internal fun quranDatabaseBuilder(): RoomDatabase.Builder<QuranDatabase> =
    Room.databaseBuilder<QuranDatabase>(name = File(appDataDirectory(), DATABASE_FILE_NAME).absolutePath)

/** `~/.quran`, created on first use. */
private fun appDataDirectory(): File = File(System.getProperty("user.home"), ".quran").apply { mkdirs() }
