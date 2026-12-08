package io.github.haithamassoli44.quran.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.haithamassoli44.quran.data.settings.SettingsRepository
import io.github.haithamassoli44.quran.data.settings.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class AppViewModel(
    settingsRepository: SettingsRepository,
) : ViewModel() {
    /** The theme the reader picked; `null` until it has been read from storage. */
    val themeMode: StateFlow<ThemeMode?> =
        settingsRepository.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)
}
