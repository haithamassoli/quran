package com.haithamassoli.mathani.data.di

import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.haithamassoli.mathani.data.db.DATABASE_FILE_NAME
import com.haithamassoli.mathani.data.db.MathaniDatabase
import com.haithamassoli.mathani.data.pack.BundledPack
import com.haithamassoli.mathani.data.pack.DatabaseStore
import com.haithamassoli.mathani.data.pack.DirectoryPack
import com.haithamassoli.mathani.data.settings.SETTINGS_FILE_NAME
import com.haithamassoli.mathani.data.settings.createSettingsDataStore
import org.koin.core.module.Module
import org.koin.dsl.module
import java.io.File

internal actual fun platformDataModule(): Module =
    module {
        single<RoomDatabase.Builder<MathaniDatabase>> { mathaniDatabaseBuilder() }
        single { createSettingsDataStore { File(appDataDirectory(), SETTINGS_FILE_NAME).absolutePath } }
        // QURAN_PACK_DIR (system property or environment variable) names the pack; otherwise ~/.quran/quran-data.
        single { DirectoryPack(DirectoryPack.configuredDirectory() ?: File(appDataDirectory(), "quran-data")) }
        single<BundledPack> { get<DirectoryPack>() }
        single<DatabaseStore> { get<DirectoryPack>() }
    }

internal fun mathaniDatabaseBuilder(): RoomDatabase.Builder<MathaniDatabase> =
    Room.databaseBuilder<MathaniDatabase>(name = File(appDataDirectory(), DATABASE_FILE_NAME).absolutePath)

/** `~/.quran`, created on first use. */
private fun appDataDirectory(): File = File(System.getProperty("user.home"), ".quran").apply { mkdirs() }
