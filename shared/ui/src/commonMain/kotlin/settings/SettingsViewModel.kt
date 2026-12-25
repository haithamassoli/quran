package com.haithamassoli.aywabayan.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The preferences of the settings screen. Every change is written to [SettingsRepository] right away.
 *
 * TooManyFunctions is suppressed: each row of the screen needs its own setter, and they share nothing else to split by.
 */
@Suppress("TooManyFunctions")
class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    logger: Logger,
) : ViewModel() {
    private val logger = logger.withTag("Settings")

    val themeMode: StateFlow<ThemeMode> = settingsRepository.themeMode.asState(ThemeMode.Default)

    /** «خلفية سوداء للمظهر الداكن»: the whole app on pure black while the dark theme is on. */
    val blackBackground: StateFlow<Boolean> = settingsRepository.blackBackground.asState(false)

    /** «خلفية بيضاء للمظهر الفاتح»: the whole app on white instead of the theme's own colour while the light theme is on. */
    val whiteBackground: StateFlow<Boolean> = settingsRepository.whiteBackground.asState(false)

    /** «خلفية كريمية للمظهر الفاتح»: the whole app on cream instead of the colour «السمة» gives it. */
    val creamBackground: StateFlow<Boolean> = settingsRepository.creamBackground.asState(false)

    /** «السمة»: the colours of the page's frames, or of the whole app. */
    val ornamentStyle: StateFlow<OrnamentStyle> = settingsRepository.ornamentStyle.asState(OrnamentStyle.Default)

    fun setOrnamentStyle(style: OrnamentStyle) {
        viewModelScope.launch {
            settingsRepository.setOrnamentStyle(style)
            logger.d { "Ornaments set to ${style.id}" }
        }
    }

    /** «التفصيل الموضوعي»: shade alternating topic sections on the page. */
    val topicSections: StateFlow<Boolean> = settingsRepository.topicSections.asState(false)
    val similarMarks: StateFlow<Boolean> = settingsRepository.similarMarks.asState(false)

    /** «في القرآن كله»: those lines also where the reader memorized none of it. */
    val similarEverywhere: StateFlow<Boolean> = settingsRepository.similarEverywhere.asState(false)

    fun setSimilarEverywhere(everywhere: Boolean) {
        viewModelScope.launch { settingsRepository.setSimilarEverywhere(everywhere) }
    }

    val volumeButtons = settingsRepository.volumeButtons.asState(true)

    fun setVolumeButtons(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setVolumeButtons(enabled) }
    }

    val verticalScroll = settingsRepository.verticalScroll.asState(false)

    fun setVerticalScroll(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setVerticalScroll(enabled) }
    }

    /** «صفحتان في الوضع الأفقي»: facing pages on a phone on its side too. */
    val compactSpread = settingsRepository.compactSpread.asState(false)

    fun setCompactSpread(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setCompactSpread(enabled) }
    }

    val keepAwake = settingsRepository.keepAwake.asState(true)

    fun setKeepAwake(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setKeepAwake(enabled) }
    }

    /** «عدم الإزعاج أثناء القراءة», which works only while the system allows it too. */
    val doNotDisturb = settingsRepository.doNotDisturb.asState(false)

    fun setDoNotDisturb(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDoNotDisturb(enabled) }
    }

    /** The memorization preferences the reader changes once, not during an exercise. */
    val memorization: StateFlow<MemorizationPreferences> =
        settingsRepository.memorization.asState(MemorizationPreferences())

    fun updateMemorization(transform: (MemorizationPreferences) -> MemorizationPreferences) {
        viewModelScope.launch { settingsRepository.updateMemorization(transform) }
    }

    fun setBackgroundListening(allowed: Boolean) {
        viewModelScope.launch { settingsRepository.setBackgroundListening(allowed) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
            logger.d { "Theme set to ${mode.id}" }
        }
    }

    fun setBlackBackground(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setBlackBackground(enabled)
            logger.d { "Black background ${if (enabled) "on" else "off"}" }
        }
    }

    fun setWhiteBackground(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setWhiteBackground(enabled)
            logger.d { "White background ${if (enabled) "on" else "off"}" }
        }
    }

    fun setCreamBackground(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setCreamBackground(enabled)
            logger.d { "Cream background ${if (enabled) "on" else "off"}" }
        }
    }

    fun setTopicSections(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setTopicSections(enabled)
            logger.d { "Topic sections ${if (enabled) "on" else "off"}" }
        }
    }

    fun setSimilarMarks(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setSimilarMarks(enabled)
            logger.d { "Lines under similar passages ${if (enabled) "on" else "off"}" }
        }
    }

    // The initial values are the repository defaults, so the first frame already shows what will be read.
    private fun <T> Flow<T>.asState(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), initial)

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
