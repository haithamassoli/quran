package io.github.haithamassoli44.quran.data.settings

import kotlinx.coroutines.flow.Flow

/** The reader's preferences, persisted on the device. */
interface SettingsRepository {
    /** The selected theme; [ThemeMode.Default] until the reader picks one. Emits again on every change. */
    val themeMode: Flow<ThemeMode>

    suspend fun setThemeMode(mode: ThemeMode)
}
