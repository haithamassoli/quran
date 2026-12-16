package com.haithamassoli.aywabayan.data.settings

import kotlinx.coroutines.flow.Flow

/** Memorization is temporary. Only the reading views survive a restart. */
enum class PageMode { READING, TAJWEED, TAFSIR }

/** Ways to move through the mushaf. */
interface ReaderNavigationSettings {
    /** Use the hardware volume buttons to turn pages or step through memorization. */
    val volumeButtons: Flow<Boolean>

    suspend fun setVolumeButtons(enabled: Boolean)

    /** Continuous scrolling in reading mode. Off keeps the original right-to-left page turns. */
    val verticalScroll: Flow<Boolean>

    suspend fun setVerticalScroll(enabled: Boolean)

    /** The reader has hidden the bars with a tap, so they know how to bring them back. */
    val barsIntroduced: Flow<Boolean>

    suspend fun introduceBars()
}

/** The reader's preferences, persisted on the device. */
interface SettingsRepository : ReaderNavigationSettings {
    /** Shared by all reader modes, independent of any previous memorization tips. */
    val tourCompleted: Flow<Boolean>

    /** Returns false on a storage error so the current session can still continue. */
    suspend fun completeTour(): Boolean

    /** Prevent dimming while the reader is in the foreground, in any mode. */
    val keepAwake: Flow<Boolean>

    suspend fun setKeepAwake(enabled: Boolean)

    val memorization: Flow<MemorizationPreferences>

    /** Changes the stored preferences in one transaction, for edits that must not drop a concurrent mark. */
    suspend fun updateMemorization(transform: (MemorizationPreferences) -> MemorizationPreferences)

    /** How ayahs were shared last ([SharePreferences]). */
    val sharing: Flow<SharePreferences>

    suspend fun updateSharing(transform: (SharePreferences) -> SharePreferences)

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

    val pageMode: Flow<PageMode>

    suspend fun setPageMode(mode: PageMode)

    /**
     * The tafsirs the reader chose for the tafsir mode, in the order they are shown under each ayah, as stable
     * ids (a book's slug, or an id of an ayah-level section); `null` until the reader chooses. Ids of books that
     * are not on the device any more stay in the list, so a book downloaded again takes its place back.
     */
    val tafsirSelection: Flow<List<String>?>

    suspend fun setTafsirSelection(ids: List<String>)

    /**
     * Whether the tafsir mode shows the Quran text alone, without the chosen tafsirs. Kept apart from
     * [tafsirSelection] so that turning it off brings back the tafsirs in the order the reader left them.
     */
    val quranTextOnly: Flow<Boolean>

    /**
     * Saves [ids] as the [tafsirSelection] and [quranTextOnly] in one write, so that the tafsir mode never reads
     * one without the other (a tafsir added while it brings the tafsirs back, but the Quran text still chosen).
     */
    suspend fun setTafsirChoice(
        ids: List<String>,
        quranTextOnly: Boolean,
    )
}

/** Replace the full set after an exercise. Individual setting edits use updateMemorization. */
suspend fun SettingsRepository.setMemorization(value: MemorizationPreferences) {
    updateMemorization { value }
}
