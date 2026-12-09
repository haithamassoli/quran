package io.github.haithamassoli44.quran.data.di

import androidx.room3.Room
import androidx.room3.RoomDatabase
import io.github.haithamassoli44.quran.data.db.DATABASE_FILE_NAME
import io.github.haithamassoli44.quran.data.db.QuranDatabase
import io.github.haithamassoli44.quran.data.pack.BundleDirectoryPack
import io.github.haithamassoli44.quran.data.pack.BundledPack
import io.github.haithamassoli44.quran.data.pack.DatabaseStore
import io.github.haithamassoli44.quran.data.settings.SETTINGS_FILE_NAME
import io.github.haithamassoli44.quran.data.settings.createSettingsDataStore
import kotlinx.cinterop.ExperimentalForeignApi
import org.koin.core.module.Module
import org.koin.dsl.module
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

internal actual fun platformDataModule(): Module =
    module {
        single<RoomDatabase.Builder<QuranDatabase>> { quranDatabaseBuilder() }
        single { createSettingsDataStore { "${applicationSupportDirectory()}/$SETTINGS_FILE_NAME" } }
        single { BundleDirectoryPack.inMainBundle() }
        single<BundledPack> { get<BundleDirectoryPack>() }
        single<DatabaseStore> { get<BundleDirectoryPack>() }
    }

internal fun quranDatabaseBuilder(): RoomDatabase.Builder<QuranDatabase> =
    Room.databaseBuilder<QuranDatabase>(name = "${applicationSupportDirectory()}/$DATABASE_FILE_NAME")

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
