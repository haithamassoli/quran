package com.haithamassoli.aywabayan.data.di

import androidx.datastore.core.IOException
import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.haithamassoli.aywabayan.data.account.KeychainVault
import com.haithamassoli.aywabayan.data.account.Vault
import com.haithamassoli.aywabayan.data.db.AyWaBayanDatabase
import com.haithamassoli.aywabayan.data.db.DATABASE_FILE_NAME
import com.haithamassoli.aywabayan.data.mushaf.TajweedFonts
import com.haithamassoli.aywabayan.data.pack.BundleDirectoryPack
import com.haithamassoli.aywabayan.data.pack.BundledPack
import com.haithamassoli.aywabayan.data.pack.DatabaseStore
import com.haithamassoli.aywabayan.data.pack.PackDatabases
import com.haithamassoli.aywabayan.data.settings.DEVICE_SETTINGS_FILE_NAME
import com.haithamassoli.aywabayan.data.settings.SETTINGS_FILE_NAME
import com.haithamassoli.aywabayan.data.settings.createSettingsDataStore
import com.haithamassoli.aywabayan.data.study.BUNDLED_TAFSIRS_DIRECTORY
import com.haithamassoli.aywabayan.data.study.DirectoryTafsirSource
import com.haithamassoli.aywabayan.data.study.HostedTafsirSource
import com.haithamassoli.aywabayan.data.study.QuranpediaTafsirSource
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
import kotlin.concurrent.Volatile

internal actual fun platformDataModule(): Module =
    module {
        single<suspend () -> String>(named(AUDIO_STORAGE_DIR)) {
            val folder = BackupExcludedFolder("recitations")
            suspend { folder.path() }
        }
        single {
            // The pages opened may go when the system wants room; the mushaf downloaded on purpose stays.
            val folder = BackupExcludedFolder("tajweed-fonts")
            TajweedFonts(NSTemporaryDirectory(), downloads = { folder.path() })
        }
        single<RoomDatabase.Builder<AyWaBayanDatabase>> { ayWaBayanDatabaseBuilder() }
        single { createSettingsDataStore { "${applicationSupportDirectory()}/$SETTINGS_FILE_NAME" } }
        single<Vault> { KeychainVault() }
        single(named(DEVICE_SETTINGS)) {
            val folder = BackupExcludedFolder("device")
            createSettingsDataStore {
                val path = folder.path()
                // Reads as nothing allowed: better than a consent that a backup carries to another phone.
                if (!folder.excluded) throw IOException("The device settings cannot be kept out of the backup")
                "$path/$DEVICE_SETTINGS_FILE_NAME"
            }
        }
        single { BundleDirectoryPack.inMainBundle() }
        single<BundledPack> { get<BundleDirectoryPack>() }
        single<DatabaseStore> { get<BundleDirectoryPack>() }

        // Downloaded tafsirs go in Application Support, next to the Room database, but out of iCloud backups:
        // they can be installed again, and Apple asks apps not to back up what can be downloaded again.
        single<suspend () -> String>(named(TAFSIR_STORAGE_DIR)) {
            val folder = BackupExcludedFolder("downloaded-tafsirs")
            suspend { folder.path() }
        }
        single<suspend () -> String>(named(TAFSIR_INDEX_DIR)) {
            val folder = BackupExcludedFolder("tafsir-indexes")
            suspend { folder.path() }
        }
        // Next to the database and settings it can put back, so the device's backup keeps it with them.
        single<suspend () -> String>(named(BACKUP_STORAGE_DIR)) {
            suspend { "${applicationSupportDirectory()}/backup" }
        }
        // Development builds may supply local copies through QURAN_TAFSIRS_DIR.
        single<TafsirSource> {
            val bundled =
                DirectoryTafsirSource(files = get()) {
                    NSBundle.mainBundle.resourcePath?.let { "$it/$BUNDLED_TAFSIRS_DIRECTORY" }
                }
            val others = HostedTafsirSource(bundled, WahyTafsirSource(bundled))
            QuranpediaTafsirSource(bundled, others, get<PackDatabases>().core)
        }
    }

internal fun ayWaBayanDatabaseBuilder(): RoomDatabase.Builder<AyWaBayanDatabase> =
    Room.databaseBuilder<AyWaBayanDatabase>(name = "${applicationSupportDirectory()}/$DATABASE_FILE_NAME")

/**
 * A folder of Application Support kept out of backups, resolved once: every file the listening library touches
 * asks for its folder, and URLForDirectory with create = true makes and checks Application Support again on each
 * call.
 *
 * The path is kept once it resolved and the exclusion once it worked, so a failure is retried on the next call.
 * The callers run on the threads of blockingDispatcher, hence the volatile fields: a thread sees what another one
 * stored.
 * Two threads may still resolve or exclude it at the same time, which only repeats the same work.
 */
private class BackupExcludedFolder(
    private val name: String,
) {
    @Volatile private var resolved: String? = null

    @Volatile var excluded = false
        private set

    fun path(): String {
        val path = resolved ?: "${applicationSupportDirectory()}/$name".also { resolved = it }
        if (!excluded) excluded = excludeFromBackup(path)
        return path
    }
}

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
