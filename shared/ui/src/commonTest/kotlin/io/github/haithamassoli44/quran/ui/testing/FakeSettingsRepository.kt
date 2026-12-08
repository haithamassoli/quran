package io.github.haithamassoli44.quran.ui.testing

import io.github.haithamassoli44.quran.data.settings.SettingsRepository
import io.github.haithamassoli44.quran.data.settings.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeSettingsRepository(
    initial: ThemeMode = ThemeMode.Default,
) : SettingsRepository {
    private val state = MutableStateFlow(initial)

    val stored: ThemeMode get() = state.value

    override val themeMode: Flow<ThemeMode> = state

    override suspend fun setThemeMode(mode: ThemeMode) {
        state.value = mode
    }
}
