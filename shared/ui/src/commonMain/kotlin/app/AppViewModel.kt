package com.haithamassoli.aywabayan.ui.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.pack.DataPack
import com.haithamassoli.aywabayan.data.pack.DataPackState
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import com.haithamassoli.aywabayan.ui.designsystem.attempt
import com.haithamassoli.aywabayan.ui.tour.News
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * App-wide state: the theme, and the data pack every screen depends on. Creating it starts the pack install,
 * so the databases are being copied while the first frame is drawn.
 */
class AppViewModel(
    private val settingsRepository: SettingsRepository,
    private val dataPack: DataPack,
) : ViewModel() {
    /** The theme the reader picked; `null` until it has been read from storage. */
    val themeMode: StateFlow<ThemeMode?> =
        settingsRepository.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    /** The whole app on pure black in the dark theme. */
    val blackBackground: StateFlow<Boolean> =
        settingsRepository.blackBackground.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = false)

    /** The whole app on white in the light theme. */
    val whiteBackground: StateFlow<Boolean> =
        settingsRepository.whiteBackground.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = false)

    /** The whole app on cream in the light theme, where «السمة» gives it another colour. */
    val creamBackground: StateFlow<Boolean> =
        settingsRepository.creamBackground.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = false)

    /** «السمة»; `null` until read, as a guess would show the app in other colours and decode their frames for nothing. */
    val ornamentStyle: StateFlow<OrnamentStyle?> =
        settingsRepository.ornamentStyle.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    /** Whether the data pack is ready; the app shows its screens only once it is [DataPackState.Ready]. */
    val packState: StateFlow<DataPackState> = dataPack.state

    // Read once so that a later preference edit cannot interrupt a reader, even if saving failed.
    private val completed = MutableStateFlow<Boolean?>(null)
    val tourCompleted: StateFlow<Boolean?> = completed.asStateFlow()

    /**
     * The last session ended on the listening screen: the app opens on it again, over the reader. Read before
     * [tourCompleted], which the screens wait for, so the first frame is already the right screen.
     */
    var reopenListening = false
        private set

    /**
     * «ما الجديد» has something this reader has not seen, who was here before it. Read before [tourCompleted] too, and
     * once: the tour of this launch tells it already. A memorization left open goes on, and the news waits for the
     * launch after it.
     */
    var newsDue = false
        private set

    init {
        installPack()
        viewModelScope.launch {
            reopenListening = settingsRepository.listeningOpen.first()
            val toured = settingsRepository.tourCompleted.first()
            newsDue =
                toured && !settingsRepository.memorizationOpen.first() &&
                settingsRepository.newsSeen.first() < News.EDITION
            completed.value = toured
        }
    }

    /** The listening screen opened or closed: the next launch opens the app the way it is now, unless a link did it. */
    internal val listeningScreen =
        LentSession { open ->
            viewModelScope.launch {
                Logger.attempt("remember the listening screen") { settingsRepository.setListeningOpen(open) }
            }
        }

    fun completeTour() {
        completed.value = true
        viewModelScope.launch {
            if (!settingsRepository.completeTour(News.EDITION)) Logger.w { "Could not save tour completion" }
        }
    }

    fun seeNews() {
        newsDue = false
        viewModelScope.launch {
            Logger.attempt("remember the news seen") { settingsRepository.markNewsSeen(News.EDITION) }
        }
    }

    /** Checks the pack again after it was [DataPackState.Failed] (e.g. the disk was full). */
    fun retryPackInstall() {
        installPack()
    }

    private fun installPack() {
        viewModelScope.launch { dataPack.ensureInstalled() }
    }
}
