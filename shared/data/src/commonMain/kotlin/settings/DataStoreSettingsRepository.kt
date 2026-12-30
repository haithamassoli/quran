package com.haithamassoli.aywabayan.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import okio.Path.Companion.toPath
import kotlin.time.Clock

internal const val SETTINGS_FILE_NAME = "settings.preferences_pb"

/** What the reader allows on this device only. The platforms keep the file out of the system's backup. */
internal const val DEVICE_SETTINGS_FILE_NAME = "device.preferences_pb"

/** Creates the settings store. [producePath] returns the absolute path of a file ending in `.preferences_pb`. */
internal fun createSettingsDataStore(producePath: () -> String): DataStore<Preferences> =
    KeptPreferences(PreferenceDataStoreFactory.createWithPath(produceFile = { producePath().toPath() }))

/** @param device the store of [DEVICE_SETTINGS_FILE_NAME]; the tests that do not look at it use one store. */
internal class DataStoreSettingsRepository(
    private val dataStore: DataStore<Preferences>,
    device: DataStore<Preferences> = dataStore,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : SettingsRepository,
    AppearanceSettings by DataStoreAppearanceSettings(dataStore),
    ReaderNavigationSettings by DataStoreNavigationSettings(dataStore),
    ReadingTextSettings by DataStoreReadingTextSettings(dataStore),
    OpenSessions by DataStoreOpenSessions(dataStore),
    SimilarSettings by DataStoreSimilarSettings(dataStore),
    WirdViewSettings by DataStoreWirdViewSettings(dataStore),
    UpdatePromptSettings by DataStoreUpdatePromptSettings(dataStore),
    DeviceConsents by DataStoreDeviceConsents(device) {
    private val preferences = dataStore.readPreferences()
    private val listensInBackground =
        device.readPreferences().map { it[BACKGROUND_LISTENING] ?: false }.distinctUntilChanged()
    private val practice =
        JsonEntry(dataStore, MEMORIZATION, MEMORIZATION_UNREADABLE, ::decodePracticeOrNull) { Json.encodeToString(it) }

    override val tourCompleted: Flow<Boolean> =
        preferences.map { it[TOUR_COMPLETED] ?: false }.distinctUntilChanged()

    override suspend fun completeTour(news: Int): Boolean =
        try {
            dataStore.edit {
                it[TOUR_COMPLETED] = true
                it[NEWS_SEEN] = news
            }
            true
        } catch (_: IOException) {
            false
        }

    override val newsSeen: Flow<Int> = preferences.map { it[NEWS_SEEN] ?: 0 }.distinctUntilChanged()

    override suspend fun markNewsSeen(edition: Int) {
        dataStore.edit { it[NEWS_SEEN] = edition }
    }

    // Compared before it is read: without a KEEP_AWAKE of its own the answer is parsed out of the whole practice JSON,
    // which a change to another setting, such as the page of every turn, must not repeat.
    override val keepAwake: Flow<Boolean> =
        preferences
            .distinctUntilChanged { old, new ->
                old[KEEP_AWAKE] == new[KEEP_AWAKE] && old[MEMORIZATION] == new[MEMORIZATION]
            }.map(::keepAwakeOf)
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    override suspend fun setKeepAwake(enabled: Boolean) {
        dataStore.edit { it[KEEP_AWAKE] = enabled }
    }

    // The text holds every marked word: it is not read on the thread of the screens that follow it.
    private val followedPractice =
        combine(
            preferences
                .map { it[MEMORIZATION] }
                .distinctUntilChanged()
                .map { text -> text?.let { practice.read(it) } ?: MemorizationPreferences() }
                .flowOn(Dispatchers.Default),
            listensInBackground,
        ) { options, background -> options.copy(backgroundListening = background) }

    // A text that was read before is not waited for, as with the other settings (KeptPreferences): the reader needs the
    // options before its first page.
    override val memorization: Flow<MemorizationPreferences> =
        flow {
            val text = preferences.first()[MEMORIZATION]
            val known = if (text == null) MemorizationPreferences() else practice.known(text)
            if (known != null) emit(known.copy(backgroundListening = listensInBackground.first()))
            emitAll(followedPractice)
        }.distinctUntilChanged()

    override suspend fun updateMemorization(transform: (MemorizationPreferences) -> MemorizationPreferences) {
        practice.update { stored ->
            // Move the old flag before the first mark edit drops it from the practice JSON.
            this[KEEP_AWAKE] = keepAwakeOf(this)
            // The consent is not in the text: with it, options that did not change would look changed.
            transform(stored ?: MemorizationPreferences()).copy(backgroundListening = false)
        }
    }

    override val sharing: Flow<SharePreferences> =
        preferences.map { it[SHARING] }.distinctUntilChanged().map(::decodeSharing)

    override suspend fun updateSharing(transform: (SharePreferences) -> SharePreferences) {
        dataStore.edit { it[SHARING] = practiceJson.encodeToString(transform(decodeSharing(it[SHARING]))) }
    }

    override val reviewPrompt: Flow<ReviewPromptRecord> =
        preferences.map { it[REVIEW_PROMPT] }.distinctUntilChanged().map(::decodeReviewPrompt)

    override suspend fun updateReviewPrompt(transform: (ReviewPromptRecord) -> ReviewPromptRecord) {
        dataStore.edit {
            it[REVIEW_PROMPT] = practiceJson.encodeToString(transform(decodeReviewPrompt(it[REVIEW_PROMPT])))
        }
    }

    override val topicSections: Flow<Boolean> =
        preferences.map { it[TOPIC_SECTIONS] ?: false }.distinctUntilChanged()

    override suspend fun setTopicSections(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[TOPIC_SECTIONS] = enabled }
    }

    override val lastPage: Flow<Int?> =
        preferences.map { it[LAST_PAGE] }.distinctUntilChanged()

    override suspend fun setLastPage(page: Int) {
        dataStore.edit { preferences ->
            // Opening the app settles on the page it was left on, which is not reading it now: with a new time it would
            // win over the page read since on another device.
            if (preferences[LAST_PAGE] != page) {
                preferences[LAST_PAGE] = page
                preferences[LAST_PAGE_AT] = now()
            }
        }
    }

    override val pageMode: Flow<PageMode> = preferences.map(::pageModeOf).distinctUntilChanged()

    override suspend fun setPageMode(mode: PageMode) {
        dataStore.edit {
            it[PAGE_MODE] = mode.name
            it.remove(TAFSIR_MODE)
            it.remove(QURAN_TEXT_ONLY)
        }
    }

    override val tajweedFocus: Flow<TajweedFocus> =
        preferences.map { TajweedFocus.fromId(it[TAJWEED_FOCUS]) }.distinctUntilChanged()

    override suspend fun setTajweedFocus(focus: TajweedFocus) {
        dataStore.edit { it[TAJWEED_FOCUS] = focus.id }
    }

    // One string rather than a string set: a set does not keep the order the reader chose.
    override val tafsirSelection: Flow<List<String>?> = preferences.map(::tafsirSelectionOf).distinctUntilChanged()

    override suspend fun setTafsirSelection(ids: List<String>) {
        val joined = joinedSelection(ids)
        dataStore.edit { preferences -> preferences[TAFSIR_SELECTION] = joined }
    }
}

// The keys of the settings file, internal so that a backup (backup/UserDataBackup.kt) reads and writes the same
// entries the settings do.
internal val TOUR_COMPLETED = booleanPreferencesKey("tour_completed")
internal val NEWS_SEEN = intPreferencesKey("news_seen")
internal val KEEP_AWAKE = booleanPreferencesKey("keep_awake")
internal val MEMORIZATION = stringPreferencesKey("memorization")
internal val MEMORIZATION_UNREADABLE = stringPreferencesKey("memorization_unreadable")
internal val BACKGROUND_LISTENING = booleanPreferencesKey("background_listening")
internal val DO_NOT_DISTURB = booleanPreferencesKey("do_not_disturb")
internal val SHARING = stringPreferencesKey("sharing")
internal val REVIEW_PROMPT = stringPreferencesKey("review_prompt")
internal val THEME_MODE = stringPreferencesKey("theme_mode")
internal val BLACK_BACKGROUND = booleanPreferencesKey("black_background")
internal val WHITE_BACKGROUND = booleanPreferencesKey("white_background")
internal val CREAM_BACKGROUND = booleanPreferencesKey("cream_background")
internal val ORNAMENT_STYLE = stringPreferencesKey("ornament_style")
internal val TOPIC_SECTIONS = booleanPreferencesKey("topic_sections")
internal val SIMILAR_MARKS = booleanPreferencesKey("similar_marks")
internal val SIMILAR_EVERYWHERE = booleanPreferencesKey("similar_everywhere")
internal val WIRD_BY_PRAYER = booleanPreferencesKey("wird_by_prayer")
internal val LAST_PAGE = intPreferencesKey("last_page")

/** When [LAST_PAGE] was turned to, in milliseconds since the Unix epoch: of two devices the later page counts. */
internal val LAST_PAGE_AT = longPreferencesKey("last_page_at")

/** What the reader's account and this device agreed on for the record, and which account (account/RecordSyncStore.kt). */
internal val SYNC_RECORD = stringPreferencesKey("sync_record")
internal val SYNC_ACCOUNT = stringPreferencesKey("sync_account")
internal val PAGE_MODE = stringPreferencesKey("page_mode")
internal val TAJWEED_FOCUS = stringPreferencesKey("tajweed_focus")
internal val TAFSIR_MODE = booleanPreferencesKey("tafsir_mode")
internal val TAFSIR_SELECTION = stringPreferencesKey("tafsir_selection")

// Written by earlier versions only: the tafsir picker's «نص القرآن», which the text mushaf replaced.
internal val QURAN_TEXT_ONLY = booleanPreferencesKey("quran_text_only")

internal val VOLUME_BUTTONS = booleanPreferencesKey("volume_buttons")
internal val VERTICAL_SCROLL = booleanPreferencesKey("vertical_scroll")
internal val COMPACT_SPREAD = booleanPreferencesKey("compact_spread")
internal val BARS_INTRODUCED = booleanPreferencesKey("bars_introduced")
internal val STUDY_TIP_SEEN = booleanPreferencesKey("study_tip_seen")

internal val MEMORIZATION_OPEN = booleanPreferencesKey("memorization_open")
internal val LISTENING_OPEN = booleanPreferencesKey("listening_open")

internal val UPDATE_PROMPT = stringPreferencesKey("update_prompt")

internal val TEXT_MUSHAF_SCALE = floatPreferencesKey("text_mushaf_scale")
internal val TAFSIR_TEXT_SCALE = floatPreferencesKey("tafsir_text_scale")
internal val PINCH_TIPS_SEEN = stringSetPreferencesKey("pinch_tips_seen")

/** The view the reader opens in, as [SettingsRepository.pageMode] reads it. */
internal fun pageModeOf(prefs: Preferences): PageMode {
    // Honour the old switches until the first mode change after an upgrade.
    val stored =
        PageMode.entries.find { it.name == prefs[PAGE_MODE] }
            ?: if (prefs[TAFSIR_MODE] == true) PageMode.TAFSIR else PageMode.READING
    // The tafsir picker's former «نص القرآن» is the text mushaf now.
    return if (stored == PageMode.TAFSIR && prefs[QURAN_TEXT_ONLY] == true) PageMode.TEXT else stored
}

/** [SettingsRepository.tafsirSelection] of [prefs]. */
internal fun tafsirSelectionOf(prefs: Preferences): List<String>? =
    prefs[TAFSIR_SELECTION]?.split(SELECTION_SEPARATOR)?.filter { it.isNotEmpty() }

/** [SettingsRepository.keepAwake] of [prefs]. */
internal fun keepAwakeOf(prefs: Preferences): Boolean {
    prefs[KEEP_AWAKE]?.let { return it }
    // Earlier test builds kept it in the practice JSON.
    return try {
        val options = prefs[MEMORIZATION]?.let { Json.parseToJsonElement(it) as? JsonObject }
        (options?.get("keepAwake") as? JsonPrimitive)?.booleanOrNull ?: true
    } catch (_: SerializationException) {
        true
    }
}

// An unreadable file must not take the app down: fall back to the defaults.
internal fun DataStore<Preferences>.readPreferences(): Flow<Preferences> =
    data.catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }

private class DataStoreAppearanceSettings(
    private val dataStore: DataStore<Preferences>,
) : AppearanceSettings {
    private val preferences = dataStore.readPreferences()

    override val themeMode: Flow<ThemeMode> =
        preferences.map { ThemeMode.fromId(it[THEME_MODE]) }.distinctUntilChanged()

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { preferences -> preferences[THEME_MODE] = mode.id }
    }

    override val blackBackground: Flow<Boolean> =
        preferences.map { it[BLACK_BACKGROUND] ?: false }.distinctUntilChanged()

    override suspend fun setBlackBackground(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[BLACK_BACKGROUND] = enabled }
    }

    override val whiteBackground: Flow<Boolean> =
        preferences.map { it[WHITE_BACKGROUND] ?: false }.distinctUntilChanged()

    override suspend fun setWhiteBackground(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[WHITE_BACKGROUND] = enabled
            if (enabled) preferences[CREAM_BACKGROUND] = false
        }
    }

    override val creamBackground: Flow<Boolean> =
        preferences.map { it[CREAM_BACKGROUND] ?: false }.distinctUntilChanged()

    override suspend fun setCreamBackground(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[CREAM_BACKGROUND] = enabled
            if (enabled) preferences[WHITE_BACKGROUND] = false
        }
    }

    override val ornamentStyle: Flow<OrnamentStyle> =
        preferences.map { OrnamentStyle.fromId(it[ORNAMENT_STYLE]) }.distinctUntilChanged()

    override suspend fun setOrnamentStyle(style: OrnamentStyle) {
        dataStore.edit { preferences -> preferences[ORNAMENT_STYLE] = style.id }
    }
}

private class DataStoreNavigationSettings(
    private val dataStore: DataStore<Preferences>,
) : ReaderNavigationSettings {
    private val preferences = dataStore.readPreferences()

    override val volumeButtons: Flow<Boolean> =
        preferences.map { it[VOLUME_BUTTONS] ?: true }.distinctUntilChanged()

    override suspend fun setVolumeButtons(enabled: Boolean) {
        dataStore.edit { it[VOLUME_BUTTONS] = enabled }
    }

    override val verticalScroll: Flow<Boolean> =
        preferences.map { it[VERTICAL_SCROLL] ?: false }.distinctUntilChanged()

    override suspend fun setVerticalScroll(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[VERTICAL_SCROLL] = enabled }
    }

    override val compactSpread: Flow<Boolean> =
        preferences.map { it[COMPACT_SPREAD] ?: false }.distinctUntilChanged()

    override suspend fun setCompactSpread(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[COMPACT_SPREAD] = enabled }
    }

    override val barsIntroduced: Flow<Boolean> =
        preferences.map { it[BARS_INTRODUCED] ?: false }.distinctUntilChanged()

    override suspend fun introduceBars() {
        dataStore.edit { it[BARS_INTRODUCED] = true }
    }

    override val studyTipSeen: Flow<Boolean> =
        preferences.map { it[STUDY_TIP_SEEN] ?: false }.distinctUntilChanged()

    override suspend fun markStudyTipSeen() {
        dataStore.edit { it[STUDY_TIP_SEEN] = true }
    }
}

private class DataStoreOpenSessions(
    private val dataStore: DataStore<Preferences>,
) : OpenSessions {
    private val preferences = dataStore.readPreferences()

    override val memorizationOpen: Flow<Boolean> =
        preferences.map { it[MEMORIZATION_OPEN] ?: false }.distinctUntilChanged()

    override suspend fun setMemorizationOpen(open: Boolean) {
        dataStore.edit { it[MEMORIZATION_OPEN] = open }
    }

    override val listeningOpen: Flow<Boolean> =
        preferences.map { it[LISTENING_OPEN] ?: false }.distinctUntilChanged()

    override suspend fun setListeningOpen(open: Boolean) {
        dataStore.edit { it[LISTENING_OPEN] = open }
    }
}

private class DataStoreSimilarSettings(
    private val dataStore: DataStore<Preferences>,
) : SimilarSettings {
    private val preferences = dataStore.readPreferences()

    override val similarMarks: Flow<Boolean> =
        preferences.map { it[SIMILAR_MARKS] ?: false }.distinctUntilChanged()

    override suspend fun setSimilarMarks(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[SIMILAR_MARKS] = enabled }
    }

    override val similarEverywhere: Flow<Boolean> =
        preferences.map { it[SIMILAR_EVERYWHERE] ?: false }.distinctUntilChanged()

    override suspend fun setSimilarEverywhere(everywhere: Boolean) {
        dataStore.edit { preferences -> preferences[SIMILAR_EVERYWHERE] = everywhere }
    }
}

private class DataStoreWirdViewSettings(
    private val dataStore: DataStore<Preferences>,
) : WirdViewSettings {
    override val wirdByPrayer: Flow<Boolean> =
        dataStore.readPreferences().map { it[WIRD_BY_PRAYER] ?: false }.distinctUntilChanged()

    override suspend fun setWirdByPrayer(byPrayer: Boolean) {
        dataStore.edit { it[WIRD_BY_PRAYER] = byPrayer }
    }
}

private class DataStoreDeviceConsents(
    private val device: DataStore<Preferences>,
) : DeviceConsents {
    override val doNotDisturb: Flow<Boolean> =
        device.readPreferences().map { it[DO_NOT_DISTURB] ?: false }.distinctUntilChanged()

    override suspend fun setDoNotDisturb(enabled: Boolean) = write(DO_NOT_DISTURB, enabled)

    override suspend fun setBackgroundListening(allowed: Boolean) = write(BACKGROUND_LISTENING, allowed)

    private suspend fun write(
        key: Preferences.Key<Boolean>,
        value: Boolean,
    ) {
        try {
            device.edit { it[key] = value }
        } catch (_: IOException) {
            // The switch stays as it was. On iOS the file is refused where a backup would take it.
        }
    }
}

private class DataStoreUpdatePromptSettings(
    private val dataStore: DataStore<Preferences>,
) : UpdatePromptSettings {
    override val updatePrompt: Flow<UpdatePromptRecord> =
        dataStore
            .readPreferences()
            .map { it[UPDATE_PROMPT] }
            .distinctUntilChanged()
            .map(::decodeUpdatePrompt)

    override suspend fun updateUpdatePrompt(transform: (UpdatePromptRecord) -> UpdatePromptRecord) {
        dataStore.edit {
            it[UPDATE_PROMPT] = practiceJson.encodeToString(transform(decodeUpdatePrompt(it[UPDATE_PROMPT])))
        }
    }
}

private class DataStoreReadingTextSettings(
    private val dataStore: DataStore<Preferences>,
) : ReadingTextSettings {
    private val preferences = dataStore.readPreferences()

    override val textMushafScale: Flow<Float> =
        preferences.map { it[TEXT_MUSHAF_SCALE] ?: 1f }.distinctUntilChanged()

    override suspend fun setTextMushafScale(scale: Float) {
        dataStore.edit { it[TEXT_MUSHAF_SCALE] = scale }
    }

    override val tafsirTextScale: Flow<Float> =
        preferences.map { it[TAFSIR_TEXT_SCALE] ?: 1f }.distinctUntilChanged()

    override suspend fun setTafsirTextScale(scale: Float) {
        dataStore.edit { it[TAFSIR_TEXT_SCALE] = scale }
    }

    // By name: a mode added later, or one renamed, is simply not seen.
    override val pinchTipsSeen: Flow<Set<PageMode>> =
        preferences
            .map { prefs ->
                prefs[PINCH_TIPS_SEEN].orEmpty().mapNotNullTo(HashSet()) { name ->
                    PageMode.entries.find {
                        it.name ==
                            name
                    }
                }
            }.distinctUntilChanged()

    override suspend fun markPinchTipSeen(mode: PageMode) {
        dataStore.edit { it[PINCH_TIPS_SEEN] = it[PINCH_TIPS_SEEN].orEmpty() + mode.name }
    }
}

// Earlier test builds stored keepAwake alongside marks. Retiring that field must not discard them, and the share
// choices read with it keep the rest when a field is retired.
internal val practiceJson = Json { ignoreUnknownKeys = true }

private inline fun <reified T : Any> decodeOr(
    encoded: String?,
    default: () -> T,
): T =
    try {
        encoded?.let { practiceJson.decodeFromString<T>(it) } ?: default()
    } catch (_: SerializationException) {
        default()
    }

internal fun decodePractice(encoded: String?): MemorizationPreferences =
    encoded?.let(::decodePracticeOrNull) ?: MemorizationPreferences()

// A choice a later version drops or renames falls back to the defaults rather than failing.
internal fun decodeSharing(encoded: String?): SharePreferences = decodeOr(encoded) { SharePreferences() }

// A damaged record starts the count again rather than failing: the worst it does is ask a little later.
private fun decodeReviewPrompt(encoded: String?): ReviewPromptRecord = decodeOr(encoded) { ReviewPromptRecord() }

// A damaged record forgets a «لاحقًا»: the worst it does is offer the update again.
private fun decodeUpdatePrompt(encoded: String?): UpdatePromptRecord = decodeOr(encoded) { UpdatePromptRecord() }

private const val SELECTION_SEPARATOR = ","

internal fun joinedSelection(ids: List<String>): String {
    require(ids.none { SELECTION_SEPARATOR in it }) { "A tafsir id cannot contain the separator: $ids" }
    return ids.joinToString(SELECTION_SEPARATOR)
}
