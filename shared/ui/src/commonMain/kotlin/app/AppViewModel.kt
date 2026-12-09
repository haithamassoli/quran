package io.github.haithamassoli44.quran.ui.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.haithamassoli44.quran.data.pack.DataPack
import io.github.haithamassoli44.quran.data.pack.DataPackState
import io.github.haithamassoli44.quran.data.settings.SettingsRepository
import io.github.haithamassoli44.quran.data.settings.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * App-wide state: the theme, and the data pack every screen depends on. Creating it starts the pack install,
 * so the databases are being copied while the first frame is drawn.
 */
class AppViewModel(
    settingsRepository: SettingsRepository,
    private val dataPack: DataPack,
) : ViewModel() {
    /** The theme the reader picked; `null` until it has been read from storage. */
    val themeMode: StateFlow<ThemeMode?> =
        settingsRepository.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    /** Pure black page background in the dark theme. */
    val blackBackground: StateFlow<Boolean> =
        settingsRepository.blackBackground.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = false)

    /** Whether the data pack is ready; the app shows its screens only once it is [DataPackState.Ready]. */
    val packState: StateFlow<DataPackState> = dataPack.state

    init {
        installPack()
    }

    /** Checks the pack again after it was [DataPackState.Failed] (e.g. the disk was full). */
    fun retryPackInstall() {
        installPack()
    }

    private fun installPack() {
        viewModelScope.launch { dataPack.ensureInstalled() }
    }
}
