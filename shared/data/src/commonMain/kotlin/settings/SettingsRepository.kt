package com.haithamassoli.aywabayan.data.settings

import kotlinx.coroutines.flow.Flow

/**
 * The view of the mushaf the reader opens in. Memorization and listening are sessions over it, remembered apart
 * ([OpenSessions]). [TEXT] is the text mushaf: the ayahs as text whose size the reader sets with a pinch.
 */
enum class PageMode { READING, TAJWEED, TAFSIR, TEXT }

/**
 * The text sizes the reader sets with a pinch, as multipliers of each mode's own sizes: the text mushaf's ayahs, and
 * the ayahs and tafsirs of the tafsir mode. Kept apart, so that a large Quran text does not make every tafsir as
 * large. 1 until the reader pinches.
 */
interface ReadingTextSettings {
    val textMushafScale: Flow<Float>

    suspend fun setTextMushafScale(scale: Float)

    val tafsirTextScale: Flow<Float>

    suspend fun setTafsirTextScale(scale: Float)

    /** The modes whose pinch tip the reader has closed, or that the reader pinched in: they never show it again. */
    val pinchTipsSeen: Flow<Set<PageMode>>

    suspend fun markPinchTipSeen(mode: PageMode)
}

/** Ways to move through the mushaf. */
interface ReaderNavigationSettings {
    /** Use the hardware volume buttons to turn pages or step through memorization. */
    val volumeButtons: Flow<Boolean>

    suspend fun setVolumeButtons(enabled: Boolean)

    /** Continuous scrolling in reading mode. Off keeps the original right-to-left page turns. */
    val verticalScroll: Flow<Boolean>

    suspend fun setVerticalScroll(enabled: Boolean)

    /**
     * Two facing pages in a landscape window too low for the full spread, a phone on its side: smaller text, the
     * whole pair at a glance. Off keeps one page, wide and scrolling. Windows large enough for the full spread show
     * two pages whatever this says.
     */
    val compactSpread: Flow<Boolean>

    suspend fun setCompactSpread(enabled: Boolean)

    /** The reader has hidden the bars with a tap, so they know how to bring them back. */
    val barsIntroduced: Flow<Boolean>

    suspend fun introduceBars()

    /**
     * The reader has closed the tip that teaches the word and ayah gestures of the page, or used one of them: it never
     * shows again. Kept apart from [ReadingTextSettings.pinchTipsSeen], which teach another gesture.
     */
    val studyTipSeen: Flow<Boolean>

    suspend fun markStudyTipSeen()
}

/**
 * The sessions the reader left open when the app went away: memorization over the page, and the listening screen.
 * The next launch opens them again on top of the saved [PageMode], so leaving one, and only that, clears it. Kept
 * apart from the page mode: leaving memorization returns to the view it covered, not to the reading view.
 */
interface OpenSessions {
    val memorizationOpen: Flow<Boolean>

    suspend fun setMemorizationOpen(open: Boolean)

    val listeningOpen: Flow<Boolean>

    suspend fun setListeningOpen(open: Boolean)
}

/** What the reader allows on this device only, apart from the preferences that move to another one with a backup. */
interface DeviceConsents {
    /** [MemorizationPreferences.backgroundListening], which [SettingsRepository.updateMemorization] does not change. */
    suspend fun setBackgroundListening(allowed: Boolean)

    /**
     * Silence the phone's notifications while the mushaf is on screen (Android only). Off at first. The system's
     * permission for it stays behind on this device too, so the choice does not move without it.
     */
    val doNotDisturb: Flow<Boolean>

    suspend fun setDoNotDisturb(enabled: Boolean)
}

/** How the app and the mushaf's page look. */
interface AppearanceSettings {
    /** The selected theme; [ThemeMode.Default] until the reader picks one. Emits again on every change. */
    val themeMode: Flow<ThemeMode>

    suspend fun setThemeMode(mode: ThemeMode)

    /** Pure black mushaf background while the dark theme is active. Default `false`. */
    val blackBackground: Flow<Boolean>

    suspend fun setBlackBackground(enabled: Boolean)

    /** White mushaf background, instead of the theme's own, while the light theme is active. Default `false`. */
    val whiteBackground: Flow<Boolean>

    /** A page has one colour: turning this on turns [creamBackground] off. */
    suspend fun setWhiteBackground(enabled: Boolean)

    /**
     * Cream mushaf background, instead of the hint of its colour a style that [colours the page]
     * [OrnamentStyle.coloursPage] gives it, while the light theme is active. The others are cream already. Default
     * `false`.
     */
    val creamBackground: Flow<Boolean>

    /** A page has one colour: turning this on turns [whiteBackground] off. */
    suspend fun setCreamBackground(enabled: Boolean)

    /** «السمة», the colours of the frames and of the app; [OrnamentStyle.Default] until the reader picks one. */
    val ornamentStyle: Flow<OrnamentStyle>

    suspend fun setOrnamentStyle(style: OrnamentStyle)
}

/** The lines of «المتشابهات» on the page. */
interface SimilarSettings {
    /** A line under the words that tell an ayah from those like it (المتشابهات). Default `false`. */
    val similarMarks: Flow<Boolean>

    suspend fun setSimilarMarks(enabled: Boolean)

    /** [similarMarks] over the whole Quran also for a reader who memorized some of it. Default `false`. */
    val similarEverywhere: Flow<Boolean>

    suspend fun setSimilarEverywhere(everywhere: Boolean)
}

/** How «وردي» shows the wirds of today. */
interface WirdViewSettings {
    /** Laid out over the five prayers instead of one under the other. Default `false`. */
    val wirdByPrayer: Flow<Boolean>

    suspend fun setWirdByPrayer(byPrayer: Boolean)
}

/** The reader's preferences, persisted on the device. */
interface SettingsRepository :
    SimilarSettings,
    WirdViewSettings,
    AppearanceSettings,
    DeviceConsents,
    ReaderNavigationSettings,
    ReadingTextSettings,
    OpenSessions,
    ReviewPromptSettings,
    UpdatePromptSettings {
    /** Shared by all reader modes, independent of any previous memorization tips. */
    val tourCompleted: Flow<Boolean>

    /**
     * The tour shows what the edition [news] of «ما الجديد» would tell, which counts as seen with it. Returns false on a
     * storage error so the current session can still continue.
     */
    suspend fun completeTour(news: Int): Boolean

    /** The last edition of «ما الجديد» the reader saw. 0 before there was any. */
    val newsSeen: Flow<Int>

    suspend fun markNewsSeen(edition: Int)

    /** Prevent dimming while the reader is in the foreground, in any mode. */
    val keepAwake: Flow<Boolean>

    suspend fun setKeepAwake(enabled: Boolean)

    val memorization: Flow<MemorizationPreferences>

    /** Changes the stored preferences in one transaction, for edits that must not drop a concurrent mark. */
    suspend fun updateMemorization(transform: (MemorizationPreferences) -> MemorizationPreferences)

    /** How ayahs were shared last ([SharePreferences]). */
    val sharing: Flow<SharePreferences>

    suspend fun updateSharing(transform: (SharePreferences) -> SharePreferences)

    /** Shade alternating topic sections on the page (التفصيل الموضوعي). Default `false`. */
    val topicSections: Flow<Boolean>

    suspend fun setTopicSections(enabled: Boolean)

    /** The page the reader last had open, or `null` on first launch. */
    val lastPage: Flow<Int?>

    suspend fun setLastPage(page: Int)

    /**
     * The view the reader opens in. A tafsir mode saved with the former «نص القرآن» choice of the tafsir picker
     * opens as [PageMode.TEXT], which took its place, until the next mode change.
     */
    val pageMode: Flow<PageMode>

    suspend fun setPageMode(mode: PageMode)

    /** The rule the tajweed mushaf colours alone; [TajweedFocus.ALL] until the reader picks one. */
    val tajweedFocus: Flow<TajweedFocus>

    suspend fun setTajweedFocus(focus: TajweedFocus)

    /**
     * The tafsirs the reader chose for the tafsir mode, in the order they are shown under each ayah, as stable
     * ids (a book's slug, or an id of an ayah-level section); `null` until the reader chooses. Ids of books that
     * are not on the device any more stay in the list, so a book downloaded again takes its place back.
     */
    val tafsirSelection: Flow<List<String>?>

    suspend fun setTafsirSelection(ids: List<String>)
}

/**
 * Saves the full set after an exercise, [value], which its screen made out of [from]. What the store took in meanwhile
 * from another device of the reader stays: written over, it would pass for deleted, and be deleted there too.
 * Individual setting edits use updateMemorization.
 */
suspend fun SettingsRepository.setMemorization(
    value: MemorizationPreferences,
    from: MemorizationPreferences,
) {
    updateMemorization { stored -> if (stored == from) value else value.over(stored, from) }
}
