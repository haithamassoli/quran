package com.haithamassoli.aywabayan.data.di

import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.haithamassoli.aywabayan.data.db.AyWaBayanDatabase
import com.haithamassoli.aywabayan.data.db.DATABASE_FILE_NAME
import com.haithamassoli.aywabayan.data.mushaf.TajweedFonts
import com.haithamassoli.aywabayan.data.pack.BundleDirectoryPack
import com.haithamassoli.aywabayan.data.pack.BundledPack
import com.haithamassoli.aywabayan.data.pack.DatabaseStore
import com.haithamassoli.aywabayan.data.settings.SETTINGS_FILE_NAME
import com.haithamassoli.aywabayan.data.settings.createSettingsDataStore
import com.haithamassoli.aywabayan.data.study.BUNDLED_TAFSIRS_DIRECTORY
import com.haithamassoli.aywabayan.data.study.DirectoryTafsirSource
import com.haithamassoli.aywabayan.data.study.TafsirSource
import com.haithamassoli.aywabayan.data.study.WahyTafsirSource
import kotlinx.cinterop.ExperimentalForeignApi
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSBundle
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask

internal actual fun platformDataModule(): Module =
    module {
        single<suspend () -> String>(named(AUDIO_STORAGE_DIR)) {
            var excluded = false
            val directory: suspend () -> String = {
                val path = "${applicationSupportDirectory()}/recitations"
                if (!excluded) excluded = excludeFromBackup(path)
                path
            }
            directory
        }
        single { TajweedFonts(NSTemporaryDirectory()) }
        single<RoomDatabase.Builder<AyWaBayanDatabase>> { ayWaBayanDatabaseBuilder() }
        single { createSettingsDataStore { "${applicationSupportDirectory()}/$SETTINGS_FILE_NAME" } }
        single { BundleDirectoryPack.inMainBundle() }
        single<BundledPack> { get<BundleDirectoryPack>() }
        single<DatabaseStore> { get<BundleDirectoryPack>() }

        // Downloaded tafsirs go in Application Support, next to the Room database, but out of iCloud backups:
        // they can be installed again, and Apple asks apps not to back up what can be downloaded again.
        single<suspend () -> String>(named(TAFSIR_STORAGE_DIR)) {
            var excluded = false
            val directory: suspend () -> String = {
                val path = "${applicationSupportDirectory()}/downloaded-tafsirs"
                // Retried until it works; doing it twice from two threads is harmless.
                if (!excluded) excluded = excludeFromBackup(path)
                path
            }
            directory
        }
        // Development builds may supply local copies through QURAN_TAFSIRS_DIR.
        single<TafsirSource> {
            val bundled =
                DirectoryTafsirSource(files = get()) {
                    NSBundle.mainBundle.resourcePath?.let { "$it/$BUNDLED_TAFSIRS_DIRECTORY" }
                }
            WahyTafsirSource(bundled)
        }
    }

internal fun ayWaBayanDatabaseBuilder(): RoomDatabase.Builder<AyWaBayanDatabase> =
    Room.databaseBuilder<AyWaBayanDatabase>(name = "${applicationSupportDirectory()}/$DATABASE_FILE_NAME")

/**
 * Creates the folder [path] if needed and marks it excluded from iCloud and device backups; true when it is.
 * https://developer.apple.com/documentation/foundation/optimizing-your-app-s-data-for-icloud-backup
 */
@OptIn(ExperimentalForeignApi::class)
private fun excludeFromBackup(path: String): Boolean {
    NSFileManager.defaultManager.createDirectoryAtPath(
        path = path,
        withIntermediateDirectories = true,
        attributes = null,
        error = null,
    )
    return NSURL
        .fileURLWithPath(path, isDirectory = true)
        .setResourceValue(true, forKey = NSURLIsExcludedFromBackupKey, error = null)
}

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
