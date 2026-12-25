package com.haithamassoli.aywabayan.data.di

import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.haithamassoli.aywabayan.data.account.MemoryVault
import com.haithamassoli.aywabayan.data.account.Vault
import com.haithamassoli.aywabayan.data.db.AyWaBayanDatabase
import com.haithamassoli.aywabayan.data.db.DATABASE_FILE_NAME
import com.haithamassoli.aywabayan.data.pack.BundledPack
import com.haithamassoli.aywabayan.data.pack.DatabaseStore
import com.haithamassoli.aywabayan.data.pack.DirectoryPack
import com.haithamassoli.aywabayan.data.settings.DEVICE_SETTINGS_FILE_NAME
import com.haithamassoli.aywabayan.data.settings.SETTINGS_FILE_NAME
import com.haithamassoli.aywabayan.data.settings.createSettingsDataStore
import com.haithamassoli.aywabayan.data.study.DirectoryTafsirSource
import com.haithamassoli.aywabayan.data.study.TafsirSource
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module
import java.io.File

internal actual fun platformDataModule(): Module =
    module {
        single<suspend () -> String>(named(AUDIO_STORAGE_DIR)) {
            suspend { File(appDataDirectory(), "recitations").absolutePath }
        }
        single<RoomDatabase.Builder<AyWaBayanDatabase>> { ayWaBayanDatabaseBuilder() }
        single { createSettingsDataStore { File(appDataDirectory(), SETTINGS_FILE_NAME).absolutePath } }
        single<Vault> { MemoryVault() }
        single(named(DEVICE_SETTINGS)) {
            createSettingsDataStore { File(appDataDirectory(), DEVICE_SETTINGS_FILE_NAME).absolutePath }
        }
        // QURAN_PACK_DIR (system property or environment variable) names the pack; otherwise ~/.quran/quran-data.
        single { DirectoryPack(DirectoryPack.configuredDirectory() ?: File(appDataDirectory(), "quran-data")) }
        single<BundledPack> { get<DirectoryPack>() }
        single<DatabaseStore> { get<DirectoryPack>() }

        // Downloaded tafsirs go next to the app data.
        single<suspend () -> String>(named(TAFSIR_STORAGE_DIR)) {
            val path = File(appDataDirectory(), "downloaded-tafsirs").absolutePath
            suspend { path }
        }
        single<suspend () -> String>(named(TAFSIR_INDEX_DIR)) {
            val path = File(appDataDirectory(), "tafsir-indexes").absolutePath
            suspend { path }
        }
        single<suspend () -> String>(named(BACKUP_STORAGE_DIR)) {
            val path = File(appDataDirectory(), "backup").absolutePath
            suspend { path }
        }
        // QURAN_TAFSIRS_DIR (system property or environment variable) names a folder of <slug>.db files, such as
        // the tafsir builder's output; otherwise ~/.quran/downloadable-tafsirs.
        single<TafsirSource> {
            DirectoryTafsirSource(files = get()) {
                val configured = System.getProperty(TAFSIRS_DIR_SETTING) ?: System.getenv(TAFSIRS_DIR_SETTING)
                (configured?.let(::File) ?: File(appDataDirectory(), "downloadable-tafsirs")).absolutePath
            }
        }
    }

internal fun ayWaBayanDatabaseBuilder(): RoomDatabase.Builder<AyWaBayanDatabase> =
    Room.databaseBuilder<AyWaBayanDatabase>(name = File(appDataDirectory(), DATABASE_FILE_NAME).absolutePath)

/** `~/.quran`, created on first use. */
private fun appDataDirectory(): File = File(System.getProperty("user.home"), ".quran").apply { mkdirs() }

private const val TAFSIRS_DIR_SETTING = "QURAN_TAFSIRS_DIR"
