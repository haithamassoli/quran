package com.haithamassoli.aywabayan.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okio.Path.Companion.toPath

internal const val SETTINGS_FILE_NAME = "settings.preferences_pb"

/** Creates the settings store. [producePath] returns the absolute path of a file ending in `.preferences_pb`. */
internal fun createSettingsDataStore(producePath: () -> String): DataStore<Preferences> =
    PreferenceDataStoreFactory.createWithPath(produceFile = { producePath().toPath() })

internal class DataStoreSettingsRepository(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {
    // An unreadable file must not take the app down: fall back to the defaults.
    private val preferences: Flow<Preferences> =
        dataStore.data.catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }

    override val memorization: Flow<MemorizationPreferences> =
        preferences.map { it[MEMORIZATION] }.distinctUntilChanged().map { encoded ->
            try {
                encoded?.let { Json.decodeFromString<MemorizationPreferences>(it) } ?: MemorizationPreferences()
            } catch (_: SerializationException) {
                MemorizationPreferences()
            }
        }

    override suspend fun setMemorization(value: MemorizationPreferences) {
        dataStore.edit { it[MEMORIZATION] = Json.encodeToString(value) }
    }

    override val themeMode: Flow<ThemeMode> =
        preferences.map { ThemeMode.fromId(it[THEME_MODE]) }.distinctUntilChanged()

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { preferences -> preferences[THEME_MODE] = mode.id }
    }

    override val blackBackground: Flow<Boolean> =
        preferences.map { it[BLACK_BACKGROUND] ?: false }.distinctUntilChanged()

    override suspend fun setBlackBackground(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[BLACK_BACKGROUND] = enabled }
    }

    override val topicSections: Flow<Boolean> =
        preferences.map { it[TOPIC_SECTIONS] ?: true }.distinctUntilChanged()

    override suspend fun setTopicSections(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[TOPIC_SECTIONS] = enabled }
    }

    override val lastPage: Flow<Int?> =
        preferences.map { it[LAST_PAGE] }.distinctUntilChanged()

    override suspend fun setLastPage(page: Int) {
        dataStore.edit { preferences -> preferences[LAST_PAGE] = page }
    }

    override val tafsirMode: Flow<Boolean> =
        preferences.map { it[TAFSIR_MODE] ?: false }.distinctUntilChanged()

    override suspend fun setTafsirMode(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[TAFSIR_MODE] = enabled }
    }

    // One string rather than a string set: a set does not keep the order the reader chose.
    override val tafsirSelection: Flow<List<String>?> =
        preferences
            .map { preferences ->
                preferences[TAFSIR_SELECTION]?.split(SELECTION_SEPARATOR)?.filter { it.isNotEmpty() }
            }.distinctUntilChanged()

    override suspend fun setTafsirSelection(ids: List<String>) {
        val joined = joinedSelection(ids)
        dataStore.edit { preferences -> preferences[TAFSIR_SELECTION] = joined }
    }

    private fun joinedSelection(ids: List<String>): String {
        require(ids.none { SELECTION_SEPARATOR in it }) { "A tafsir id cannot contain the separator: $ids" }
        return ids.joinToString(SELECTION_SEPARATOR)
    }

    override val quranTextOnly: Flow<Boolean> =
        preferences.map { it[QURAN_TEXT_ONLY] ?: false }.distinctUntilChanged()

    override suspend fun setTafsirChoice(
        ids: List<String>,
        quranTextOnly: Boolean,
    ) {
        val joined = joinedSelection(ids)
        dataStore.edit { preferences ->
            preferences[TAFSIR_SELECTION] = joined
            preferences[QURAN_TEXT_ONLY] = quranTextOnly
        }
    }

    private companion object {
        val MEMORIZATION = stringPreferencesKey("memorization")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val BLACK_BACKGROUND = booleanPreferencesKey("black_background")
        val TOPIC_SECTIONS = booleanPreferencesKey("topic_sections")
        val LAST_PAGE = intPreferencesKey("last_page")
        val TAFSIR_MODE = booleanPreferencesKey("tafsir_mode")
        val TAFSIR_SELECTION = stringPreferencesKey("tafsir_selection")
        val QURAN_TEXT_ONLY = booleanPreferencesKey("quran_text_only")
        const val SELECTION_SEPARATOR = ","
    }
}
