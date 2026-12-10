package com.haithamassoli.mathani.data.di

import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.haithamassoli.mathani.data.db.DATABASE_FILE_NAME
import com.haithamassoli.mathani.data.db.MathaniDatabase
import com.haithamassoli.mathani.data.pack.BundleDirectoryPack
import com.haithamassoli.mathani.data.pack.BundledPack
import com.haithamassoli.mathani.data.pack.DatabaseStore
import com.haithamassoli.mathani.data.settings.SETTINGS_FILE_NAME
import com.haithamassoli.mathani.data.settings.createSettingsDataStore
import kotlinx.cinterop.ExperimentalForeignApi
import org.koin.core.module.Module
import org.koin.dsl.module
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

internal actual fun platformDataModule(): Module =
    module {
        single<RoomDatabase.Builder<MathaniDatabase>> { mathaniDatabaseBuilder() }
        single { createSettingsDataStore { "${applicationSupportDirectory()}/$SETTINGS_FILE_NAME" } }
        single { BundleDirectoryPack.inMainBundle() }
        single<BundledPack> { get<BundleDirectoryPack>() }
        single<DatabaseStore> { get<BundleDirectoryPack>() }
    }

internal fun mathaniDatabaseBuilder(): RoomDatabase.Builder<MathaniDatabase> =
    Room.databaseBuilder<MathaniDatabase>(name = "${applicationSupportDirectory()}/$DATABASE_FILE_NAME")

/** `Library/Application Support` of the app sandbox: private, backed up, and not shown in the Files app. */
@OptIn(ExperimentalForeignApi::class)
private fun applicationSupportDirectory(): String {
    val url =
        NSFileManager.defaultManager.URLForDirectory(
            directory = NSApplicationSupportDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = true,
            error = null,
        )
    return requireNotNull(url?.path) { "Application Support directory is not available" }
}
