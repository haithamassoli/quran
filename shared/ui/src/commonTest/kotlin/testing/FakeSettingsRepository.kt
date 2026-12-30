package com.haithamassoli.aywabayan.ui.testing

import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.data.settings.PageMode
import com.haithamassoli.aywabayan.data.settings.ReviewPromptRecord
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.data.settings.SharePreferences
import com.haithamassoli.aywabayan.data.settings.TajweedFocus
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import com.haithamassoli.aywabayan.data.settings.UpdatePromptRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeSettingsRepository(
    initial: ThemeMode = ThemeMode.Default,
) : SettingsRepository {
    var failTourWrite = false
    override val tourCompleted = MutableStateFlow(false)

    override suspend fun completeTour(news: Int): Boolean {
        if (failTourWrite) return false
        tourCompleted.value = true
        newsSeen.value = news
        return true
    }

    override val newsSeen = MutableStateFlow(0)

    override suspend fun markNewsSeen(edition: Int) {
        newsSeen.value = edition
    }

    override val keepAwake = MutableStateFlow(true)

    override val memorizationOpen = MutableStateFlow(false)

    override suspend fun setMemorizationOpen(open: Boolean) {
        memorizationOpen.value = open
    }

    override val listeningOpen = MutableStateFlow(false)

    override suspend fun setListeningOpen(open: Boolean) {
        listeningOpen.value = open
    }

    override suspend fun setKeepAwake(enabled: Boolean) {
        keepAwake.value = enabled
    }

    override val memorization = MutableStateFlow(MemorizationPreferences())

    override suspend fun updateMemorization(transform: (MemorizationPreferences) -> MemorizationPreferences) {
        memorization.value = transform(memorization.value)
    }

    override suspend fun setBackgroundListening(allowed: Boolean) {
        memorization.value = memorization.value.copy(backgroundListening = allowed)
    }

    override val doNotDisturb = MutableStateFlow(false)

    override suspend fun setDoNotDisturb(enabled: Boolean) {
        doNotDisturb.value = enabled
    }

    override val wirdByPrayer = MutableStateFlow(false)

    override suspend fun setWirdByPrayer(byPrayer: Boolean) {
        wirdByPrayer.value = byPrayer
    }

    override val sharing = MutableStateFlow(SharePreferences())

    override suspend fun updateSharing(transform: (SharePreferences) -> SharePreferences) {
        sharing.value = transform(sharing.value)
    }

    private val state = MutableStateFlow(initial)
    val blackBackgroundState = MutableStateFlow(false)
    val topicSectionsState = MutableStateFlow(false)
    override val similarMarks = MutableStateFlow(false)
    override val similarEverywhere = MutableStateFlow(false)
    val lastPageState = MutableStateFlow<Int?>(null)

    val stored: ThemeMode get() = state.value

    override val themeMode: Flow<ThemeMode> = state

    override suspend fun setThemeMode(mode: ThemeMode) {
        state.value = mode
    }

    override val blackBackground: Flow<Boolean> = blackBackgroundState

    override suspend fun setBlackBackground(enabled: Boolean) {
        blackBackgroundState.value = enabled
    }

    override val whiteBackground = MutableStateFlow(false)

    override suspend fun setWhiteBackground(enabled: Boolean) {
        whiteBackground.value = enabled
        if (enabled) creamBackground.value = false
    }

    override val creamBackground = MutableStateFlow(false)

    override suspend fun setCreamBackground(enabled: Boolean) {
        creamBackground.value = enabled
        if (enabled) whiteBackground.value = false
    }

    override val ornamentStyle = MutableStateFlow(OrnamentStyle.Default)

    override suspend fun setOrnamentStyle(style: OrnamentStyle) {
        ornamentStyle.value = style
    }

    override val volumeButtons = MutableStateFlow(true)

    override suspend fun setVolumeButtons(enabled: Boolean) {
        volumeButtons.value = enabled
    }

    override val verticalScroll = MutableStateFlow(false)

    override suspend fun setVerticalScroll(enabled: Boolean) {
        verticalScroll.value = enabled
    }

    override val compactSpread = MutableStateFlow(false)

    override suspend fun setCompactSpread(enabled: Boolean) {
        compactSpread.value = enabled
    }

    override val barsIntroduced = MutableStateFlow(true)

    override suspend fun introduceBars() {
        barsIntroduced.value = true
    }

    override val studyTipSeen = MutableStateFlow(false)

    override suspend fun markStudyTipSeen() {
        studyTipSeen.value = true
    }

    override val topicSections: Flow<Boolean> = topicSectionsState

    override suspend fun setTopicSections(enabled: Boolean) {
        topicSectionsState.value = enabled
    }

    override suspend fun setSimilarMarks(enabled: Boolean) {
        similarMarks.value = enabled
    }

    override suspend fun setSimilarEverywhere(everywhere: Boolean) {
        similarEverywhere.value = everywhere
    }

    override val lastPage: Flow<Int?> = lastPageState

    override suspend fun setLastPage(page: Int) {
        lastPageState.value = page
    }

    override val tajweedFocus = MutableStateFlow(TajweedFocus.ALL)

    override suspend fun setTajweedFocus(focus: TajweedFocus) {
        tajweedFocus.value = focus
    }

    override val pageMode = MutableStateFlow(PageMode.READING)

    override suspend fun setPageMode(mode: PageMode) {
        pageMode.value = mode
    }

    val tafsirSelectionState = MutableStateFlow<List<String>?>(null)

    override val tafsirSelection: Flow<List<String>?> = tafsirSelectionState

    override suspend fun setTafsirSelection(ids: List<String>) {
        tafsirSelectionState.value = ids
    }

    override val textMushafScale = MutableStateFlow(1f)

    override suspend fun setTextMushafScale(scale: Float) {
        textMushafScale.value = scale
    }

    override val tafsirTextScale = MutableStateFlow(1f)

    override suspend fun setTafsirTextScale(scale: Float) {
        tafsirTextScale.value = scale
    }

    override val pinchTipsSeen = MutableStateFlow<Set<PageMode>>(emptySet())

    override suspend fun markPinchTipSeen(mode: PageMode) {
        pinchTipsSeen.value += mode
    }

    override val reviewPrompt = MutableStateFlow(ReviewPromptRecord())

    override suspend fun updateReviewPrompt(transform: (ReviewPromptRecord) -> ReviewPromptRecord) {
        reviewPrompt.value = transform(reviewPrompt.value)
    }

    override val updatePrompt = MutableStateFlow(UpdatePromptRecord())

    override suspend fun updateUpdatePrompt(transform: (UpdatePromptRecord) -> UpdatePromptRecord) {
        updatePrompt.value = transform(updatePrompt.value)
    }
}
