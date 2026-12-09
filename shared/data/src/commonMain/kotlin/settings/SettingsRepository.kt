package io.github.haithamassoli44.quran.data.settings

import kotlinx.coroutines.flow.Flow

/** The reader's preferences, persisted on the device. */
interface SettingsRepository {
    /** The selected theme; [ThemeMode.Default] until the reader picks one. Emits again on every change. */
    val themeMode: Flow<ThemeMode>

    suspend fun setThemeMode(mode: ThemeMode)

    /** Pure black mushaf background while the dark theme is active. Default `false`. */
    val blackBackground: Flow<Boolean>

    suspend fun setBlackBackground(enabled: Boolean)

    /** Shade alternating topic sections on the page (التفصيل الموضوعي). Default `true`. */
    val topicSections: Flow<Boolean>

    suspend fun setTopicSections(enabled: Boolean)

    /** The page the reader last had open, or `null` on first launch. */
    val lastPage: Flow<Int?>

    suspend fun setLastPage(page: Int)
}
