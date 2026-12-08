package io.github.haithamassoli44.quran.data.di

import androidx.room3.RoomDatabase
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkRepository
import io.github.haithamassoli44.quran.data.bookmarks.RoomBookmarkRepository
import io.github.haithamassoli44.quran.data.db.QuranDatabase
import io.github.haithamassoli44.quran.data.db.buildQuranDatabase
import io.github.haithamassoli44.quran.data.settings.DataStoreSettingsRepository
import io.github.haithamassoli44.quran.data.settings.SettingsRepository
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Provides [BookmarkRepository] and [SettingsRepository].
 *
 * On Android the Koin application must also provide an `android.content.Context`
 * (`androidContext(...)` from koin-android does that).
 */
val dataModule: Module =
    module {
        includes(platformDataModule())
        single<QuranDatabase> { get<RoomDatabase.Builder<QuranDatabase>>().buildQuranDatabase() }
        single { get<QuranDatabase>().bookmarkDao() }
        single<BookmarkRepository> { RoomBookmarkRepository(dao = get()) }
        single<SettingsRepository> { DataStoreSettingsRepository(dataStore = get()) }
    }

/**
 * Platform bindings: a `RoomDatabase.Builder<QuranDatabase>` and a `DataStore<Preferences>` that point at
 * the place where the platform keeps app-private files.
 */
internal expect fun platformDataModule(): Module
