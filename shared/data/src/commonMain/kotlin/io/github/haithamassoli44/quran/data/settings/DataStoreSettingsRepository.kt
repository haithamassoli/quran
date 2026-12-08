package io.github.haithamassoli44.quran.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import okio.Path.Companion.toPath

internal const val SETTINGS_FILE_NAME = "settings.preferences_pb"

/** Creates the settings store. [producePath] returns the absolute path of a file ending in `.preferences_pb`. */
internal fun createSettingsDataStore(producePath: () -> String): DataStore<Preferences> =
    PreferenceDataStoreFactory.createWithPath(produceFile = { producePath().toPath() })

internal class DataStoreSettingsRepository(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {
    override val themeMode: Flow<ThemeMode> =
        dataStore.data
            // An unreadable file must not take the app down: fall back to the defaults.
            .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
            .map { preferences -> ThemeMode.fromId(preferences[THEME_MODE]) }
            .distinctUntilChanged()

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { preferences -> preferences[THEME_MODE] = mode.id }
    }

    private companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }
}
