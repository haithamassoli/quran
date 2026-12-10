package com.haithamassoli.aywabayan.data.di

import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.haithamassoli.aywabayan.data.db.AyWaBayanDatabase
import com.haithamassoli.aywabayan.data.db.DATABASE_FILE_NAME
import com.haithamassoli.aywabayan.data.pack.BundledPack
import com.haithamassoli.aywabayan.data.pack.DatabaseStore
import com.haithamassoli.aywabayan.data.pack.DirectoryPack
import com.haithamassoli.aywabayan.data.settings.SETTINGS_FILE_NAME
import com.haithamassoli.aywabayan.data.settings.createSettingsDataStore
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module
import java.io.File

internal actual fun platformDataModule(): Module =
    module {
        single<RoomDatabase.Builder<AyWaBayanDatabase>> { ayWaBayanDatabaseBuilder() }
        single { createSettingsDataStore { File(appDataDirectory(), SETTINGS_FILE_NAME).absolutePath } }
        // QURAN_PACK_DIR (system property or environment variable) names the pack; otherwise ~/.quran/quran-data.
        single { DirectoryPack(DirectoryPack.configuredDirectory() ?: File(appDataDirectory(), "quran-data")) }
        single<BundledPack> { get<DirectoryPack>() }
        single<DatabaseStore> { get<DirectoryPack>() }

        // Downloaded tafsirs go next to the app data.
        single<suspend () -> String>(named(TAFSIR_STORAGE_DIR)) {
            val dir = File(appDataDirectory(), "downloaded-tafsirs")
            val path: suspend () -> String = { dir.apply { mkdirs() }.absolutePath }
            path
        }
        // On the JVM the source is a "downloadable-tafsirs" sibling of the pack directory.
        single<suspend () -> String>(named(TAFSIR_SOURCE_DIR)) {
            val pack = get<DirectoryPack>()
            val path: suspend () -> String = {
                val packDir = DirectoryPack.configuredDirectory() ?: File(appDataDirectory(), "quran-data")
                File(packDir.parentFile ?: packDir, "downloadable-tafsirs").absolutePath
            }
            path
        }
    }

internal fun ayWaBayanDatabaseBuilder(): RoomDatabase.Builder<AyWaBayanDatabase> =
    Room.databaseBuilder<AyWaBayanDatabase>(name = File(appDataDirectory(), DATABASE_FILE_NAME).absolutePath)

/** `~/.quran`, created on first use. */
private fun appDataDirectory(): File = File(System.getProperty("user.home"), ".quran").apply { mkdirs() }
