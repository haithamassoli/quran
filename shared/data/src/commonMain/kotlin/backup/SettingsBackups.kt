package com.haithamassoli.aywabayan.data.backup

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.backup.Backup
import com.haithamassoli.aywabayan.core.backup.BackupIds
import com.haithamassoli.aywabayan.core.backup.BackupLimits
import com.haithamassoli.aywabayan.core.backup.ListeningBackgroundBackup
import com.haithamassoli.aywabayan.core.backup.ListeningBackup
import com.haithamassoli.aywabayan.core.backup.ShareFormatBackup
import com.haithamassoli.aywabayan.core.backup.ShareImageThemeBackup
import com.haithamassoli.aywabayan.core.backup.ShareScriptBackup
import com.haithamassoli.aywabayan.core.backup.SharingBackup
import com.haithamassoli.aywabayan.core.backup.ThemeBackup
import com.haithamassoli.aywabayan.data.listening.LISTENING_PREFERENCES
import com.haithamassoli.aywabayan.data.listening.ListeningPreferences
import com.haithamassoli.aywabayan.data.settings.BLACK_BACKGROUND
import com.haithamassoli.aywabayan.data.settings.COMPACT_SPREAD
import com.haithamassoli.aywabayan.data.settings.KEEP_AWAKE
import com.haithamassoli.aywabayan.data.settings.LAST_PAGE
import com.haithamassoli.aywabayan.data.settings.MEMORIZATION
import com.haithamassoli.aywabayan.data.settings.ORNAMENT_STYLE
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.data.settings.PAGE_MODE
import com.haithamassoli.aywabayan.data.settings.PageMode
import com.haithamassoli.aywabayan.data.settings.QURAN_TEXT_ONLY
import com.haithamassoli.aywabayan.data.settings.SHARING
import com.haithamassoli.aywabayan.data.settings.ShareFormat
import com.haithamassoli.aywabayan.data.settings.ShareImageTheme
import com.haithamassoli.aywabayan.data.settings.SharePreferences
import com.haithamassoli.aywabayan.data.settings.ShareScript
import com.haithamassoli.aywabayan.data.settings.TAFSIR_MODE
import com.haithamassoli.aywabayan.data.settings.TAFSIR_SELECTION
import com.haithamassoli.aywabayan.data.settings.TAFSIR_TEXT_SCALE
import com.haithamassoli.aywabayan.data.settings.TEXT_MUSHAF_SCALE
import com.haithamassoli.aywabayan.data.settings.THEME_MODE
import com.haithamassoli.aywabayan.data.settings.TOPIC_SECTIONS
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import com.haithamassoli.aywabayan.data.settings.VERTICAL_SCROLL
import com.haithamassoli.aywabayan.data.settings.WHITE_BACKGROUND
import com.haithamassoli.aywabayan.data.settings.decodePractice
import com.haithamassoli.aywabayan.data.settings.joinedSelection
import com.haithamassoli.aywabayan.data.settings.practiceJson
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Writes [backup]'s settings into [this], the settings file being edited. Each entry the file carries is set, or
 * removed back to its default when the file says `null`; the device's own entries stay.
 */
internal fun MutablePreferences.applyBackup(backup: Backup) {
    val reading = backup.reading
    setOrRemove(LAST_PAGE, reading.lastPage)
    this[PAGE_MODE] = reading.mode.mappedTo<PageMode>().name
    // The switches of earlier versions would override the mode the file chose.
    remove(TAFSIR_MODE)
    remove(QURAN_TEXT_ONLY)

    val display = backup.display
    this[THEME_MODE] = display.theme.toDevice().id
    this[BLACK_BACKGROUND] = display.blackBackground
    setOrRemove(WHITE_BACKGROUND, display.whiteBackground)
    setOrRemove(ORNAMENT_STYLE, display.ornaments?.mappedTo<OrnamentStyle>()?.id)
    this[TOPIC_SECTIONS] = display.topicSections
    this[TEXT_MUSHAF_SCALE] = display.textMushafScale.coerceIn(BackupLimits.MIN_SCALE, BackupLimits.MAX_SCALE)
    this[TAFSIR_TEXT_SCALE] = display.tafsirTextScale.coerceIn(BackupLimits.MIN_SCALE, BackupLimits.MAX_SCALE)
    this[VERTICAL_SCROLL] = display.verticalScroll
    setOrRemove(COMPACT_SPREAD, display.compactSpread)
    this[KEEP_AWAKE] = display.keepAwake
    setOrRemove(TAFSIR_SELECTION, display.tafsirSelection?.let(::joinedSelection))

    // What the file does not carry stays as the device had it: the recitation's introduction was read here.
    val current = decodePractice(this[MEMORIZATION])
    this[MEMORIZATION] = Json.encodeToString(backup.memorization.toDevice(current))
    this[SHARING] = practiceJson.encodeToString(backup.sharing.toDevice())
    // Listening never opened is no entry at all: writing one would choose a surah the reader never chose.
    val listening = backup.listening
    if (listening == NEVER_LISTENED) {
        remove(LISTENING_PREFERENCES)
    } else {
        this[LISTENING_PREFERENCES] = Json.encodeToString(listening.toDevice())
    }
}

private fun <T> MutablePreferences.setOrRemove(
    key: Preferences.Key<T>,
    value: T?,
) {
    if (value == null) remove(key) else this[key] = value
}

/** The listening choices as saved; `null` when the reader never opened the listening screen. */
internal fun listeningOf(preferences: Preferences): ListeningPreferences? =
    try {
        preferences[LISTENING_PREFERENCES]?.let { Json.decodeFromString<ListeningPreferences>(it) }
    } catch (_: SerializationException) {
        null
    }

/** What a device exports before the listening screen ever saved a choice. */
private val NEVER_LISTENED: ListeningBackup = listeningOf(emptyPreferences()).toBackup()

internal fun ListeningPreferences?.toBackup(): ListeningBackup {
    val saved = this ?: ListeningPreferences()
    return ListeningBackup(
        surah = this?.surah?.takeIf { it in 1..TOTAL_SURAHS },
        positions =
            saved.positions
                .filter { (surah, ayah) -> AyahKey.isValid(surah, ayah) }
                .mapKeys { (surah, _) -> surah.toString() },
        reciter = saved.reciter.takeIf { it.isNotEmpty() && BackupIds.isReciter(it) },
        speed = saved.speed.coerceIn(BackupLimits.MIN_SPEED, BackupLimits.MAX_SPEED),
        background =
            ListeningBackgroundBackup.entries.find { it.name == saved.background } ?: ListeningBackgroundBackup.SURAH,
    )
}

private fun ListeningBackup.toDevice() =
    ListeningPreferences(
        surah = surah ?: 1,
        positions = positions.mapKeys { (surah, _) -> surah.toInt() },
        reciter = reciter.orEmpty(),
        // The listening screen's own names (ListeningBackground), which the file writes in lower case.
        background = background.name,
        speed = speed,
    )

internal fun SharePreferences.toBackup() =
    SharingBackup(
        format = if (format == ShareFormat.TEXT) ShareFormatBackup.TEXT else ShareFormatBackup.IMAGE,
        script = ShareScriptBackup.valueOf(script.name),
        tafsir = tafsir?.takeIf { it.isNotEmpty() && !it.startsWith('@') && BackupIds.isSource(it) },
        imageTheme =
            if (imageTheme ==
                ShareImageTheme.DARK
            ) {
                ShareImageThemeBackup.DARK
            } else {
                ShareImageThemeBackup.LIGHT
            },
        showAppName = showAppName,
    )

private fun SharingBackup.toDevice() =
    SharePreferences(
        format = if (format == ShareFormatBackup.TEXT) ShareFormat.TEXT else ShareFormat.IMAGE,
        script = ShareScript.valueOf(script.name),
        tafsir = tafsir,
        imageTheme = if (imageTheme == ShareImageThemeBackup.DARK) ShareImageTheme.DARK else ShareImageTheme.LIGHT,
        showAppName = showAppName,
    )

internal fun ThemeMode.toBackup() =
    when (this) {
        ThemeMode.SYSTEM -> ThemeBackup.SYSTEM
        ThemeMode.LIGHT -> ThemeBackup.LIGHT
        ThemeMode.DARK -> ThemeBackup.DARK
    }

/** Sepia was the web's paper theme, since removed: an older file that names it opens light. */
private fun ThemeBackup.toDevice() =
    when (this) {
        ThemeBackup.SYSTEM -> ThemeMode.SYSTEM
        ThemeBackup.LIGHT, ThemeBackup.SEPIA -> ThemeMode.LIGHT
        ThemeBackup.DARK -> ThemeMode.DARK
    }

private const val TOTAL_SURAHS = 114
