package com.haithamassoli.aywabayan.data.di

import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.haithamassoli.aywabayan.data.db.AyWaBayanDatabase
import com.haithamassoli.aywabayan.data.db.DATABASE_FILE_NAME
import com.haithamassoli.aywabayan.data.pack.BundleDirectoryPack
import com.haithamassoli.aywabayan.data.pack.BundledPack
import com.haithamassoli.aywabayan.data.pack.DatabaseStore
import com.haithamassoli.aywabayan.data.settings.SETTINGS_FILE_NAME
import com.haithamassoli.aywabayan.data.settings.createSettingsDataStore
import kotlinx.cinterop.ExperimentalForeignApi
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSBundle
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

internal actual fun platformDataModule(): Module =
    module {
        single<RoomDatabase.Builder<AyWaBayanDatabase>> { ayWaBayanDatabaseBuilder() }
        single { createSettingsDataStore { "${applicationSupportDirectory()}/$SETTINGS_FILE_NAME" } }
        single { BundleDirectoryPack.inMainBundle() }
        single<BundledPack> { get<BundleDirectoryPack>() }
        single<DatabaseStore> { get<BundleDirectoryPack>() }

        // Downloaded tafsirs go in Application Support, next to the Room database.
        single<suspend () -> String>(named(TAFSIR_STORAGE_DIR)) {
            val path: suspend () -> String = { "${applicationSupportDirectory()}/downloaded-tafsirs" }
            path
        }
        // On iOS the source is the bundle's quran-data/downloadable-tafsirs folder.
        single<suspend () -> String>(named(TAFSIR_SOURCE_DIR)) {
            val path: suspend () -> String = { "${NSBundle.mainBundle.resourcePath}/quran-data/downloadable-tafsirs" }
            path
        }
    }

internal fun ayWaBayanDatabaseBuilder(): RoomDatabase.Builder<AyWaBayanDatabase> =
    Room.databaseBuilder<AyWaBayanDatabase>(name = "${applicationSupportDirectory()}/$DATABASE_FILE_NAME")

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
