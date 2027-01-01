package com.haithamassoli.aywabayan.data.backup

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.backup.Backup
import com.haithamassoli.aywabayan.core.backup.BackupIds
import com.haithamassoli.aywabayan.core.backup.BackupLimits
import com.haithamassoli.aywabayan.core.backup.ListeningBackgroundBackup
import com.haithamassoli.aywabayan.core.backup.ListeningBackup
import com.haithamassoli.aywabayan.core.backup.ListeningShuffleBackup
import com.haithamassoli.aywabayan.core.backup.ShareFormatBackup
import com.haithamassoli.aywabayan.core.backup.ShareImageThemeBackup
import com.haithamassoli.aywabayan.core.backup.ShareScriptBackup
import com.haithamassoli.aywabayan.core.backup.SharingBackup
import com.haithamassoli.aywabayan.core.backup.ThemeBackup
import com.haithamassoli.aywabayan.core.listening.ListeningFavorites
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.decodeWird
import com.haithamassoli.aywabayan.core.wird.encodeWird
import com.haithamassoli.aywabayan.core.wird.knowingTapsOf
import com.haithamassoli.aywabayan.data.hifz.HIFZ
import com.haithamassoli.aywabayan.data.hifz.dropUnreadable
import com.haithamassoli.aywabayan.data.listening.LISTENING_PREFERENCES
import com.haithamassoli.aywabayan.data.listening.ListeningPreferences
import com.haithamassoli.aywabayan.data.listening.dropUnreadableListening
import com.haithamassoli.aywabayan.data.listening.favoritesOf
import com.haithamassoli.aywabayan.data.radio.radioOf
import com.haithamassoli.aywabayan.data.radio.setRadio
import com.haithamassoli.aywabayan.data.settings.BLACK_BACKGROUND
import com.haithamassoli.aywabayan.data.settings.COMPACT_SPREAD
import com.haithamassoli.aywabayan.data.settings.CREAM_BACKGROUND
import com.haithamassoli.aywabayan.data.settings.KEEP_AWAKE
import com.haithamassoli.aywabayan.data.settings.LAST_PAGE
import com.haithamassoli.aywabayan.data.settings.LAST_PAGE_AT
import com.haithamassoli.aywabayan.data.settings.MEMORIZATION
import com.haithamassoli.aywabayan.data.settings.ORNAMENT_STYLE
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.data.settings.PAGE_MODE
import com.haithamassoli.aywabayan.data.settings.PageMode
import com.haithamassoli.aywabayan.data.settings.QURAN_TEXT_ONLY
import com.haithamassoli.aywabayan.data.settings.SHARING
import com.haithamassoli.aywabayan.data.settings.SIMILAR_EVERYWHERE
import com.haithamassoli.aywabayan.data.settings.SIMILAR_MARKS
import com.haithamassoli.aywabayan.data.settings.ShareFormat
import com.haithamassoli.aywabayan.data.settings.ShareImageTheme
import com.haithamassoli.aywabayan.data.settings.SharePreferences
import com.haithamassoli.aywabayan.data.settings.ShareScript
import com.haithamassoli.aywabayan.data.settings.TAFSIR_MODE
import com.haithamassoli.aywabayan.data.settings.TAFSIR_SELECTION
import com.haithamassoli.aywabayan.data.settings.TAFSIR_TEXT_SCALE
import com.haithamassoli.aywabayan.data.settings.TAJWEED_FOCUS
import com.haithamassoli.aywabayan.data.settings.TEXT_MUSHAF_SCALE
import com.haithamassoli.aywabayan.data.settings.THEME_MODE
import com.haithamassoli.aywabayan.data.settings.TOPIC_SECTIONS
import com.haithamassoli.aywabayan.data.settings.TajweedFocus
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import com.haithamassoli.aywabayan.data.settings.VERTICAL_SCROLL
import com.haithamassoli.aywabayan.data.settings.WHITE_BACKGROUND
import com.haithamassoli.aywabayan.data.settings.decodePractice
import com.haithamassoli.aywabayan.data.settings.dropUnreadablePractice
import com.haithamassoli.aywabayan.data.settings.joinedSelection
import com.haithamassoli.aywabayan.data.settings.practiceJson
import com.haithamassoli.aywabayan.data.wird.WIRD
import com.haithamassoli.aywabayan.data.wird.dropUnreadableWird
import kotlinx.serialization.json.Json

/**
 * Writes [backup]'s settings into [this], the settings file being edited. Each entry the file carries is set, or
 * removed back to its default when the file says `null`; the device's own entries stay. The reader is on its page [now].
 */
internal fun MutablePreferences.applyBackup(
    backup: Backup,
    now: Long,
) {
    val reading = backup.reading
    setOrRemove(LAST_PAGE, reading.lastPage)
    setOrRemove(LAST_PAGE_AT, reading.lastPage?.let { now })
    this[PAGE_MODE] = reading.mode.mappedTo<PageMode>().name
    // The switches of earlier versions would override the mode the file chose.
    remove(TAFSIR_MODE)
    remove(QURAN_TEXT_ONLY)

    val display = backup.display
    this[THEME_MODE] = display.theme.toDevice().id
    this[BLACK_BACKGROUND] = display.blackBackground
    setOrRemove(WHITE_BACKGROUND, display.whiteBackground)
    setOrRemove(CREAM_BACKGROUND, display.creamBackground)
    setOrRemove(ORNAMENT_STYLE, display.ornaments?.mappedTo<OrnamentStyle>()?.id)
    setOrRemove(TAJWEED_FOCUS, display.tajweedFocus?.mappedTo<TajweedFocus>()?.id)
    this[TOPIC_SECTIONS] = display.topicSections
    setOrRemove(SIMILAR_MARKS, display.similarMarks)
    setOrRemove(SIMILAR_EVERYWHERE, display.similarEverywhere)
    this[TEXT_MUSHAF_SCALE] = display.textMushafScale.withinScale()
    this[TAFSIR_TEXT_SCALE] = display.tafsirTextScale.withinScale()
    this[VERTICAL_SCROLL] = display.verticalScroll
    setOrRemove(COMPACT_SPREAD, display.compactSpread)
    this[KEEP_AWAKE] = display.keepAwake
    setOrRemove(TAFSIR_SELECTION, display.tafsirSelection?.let(::joinedSelection))

    // What the file does not carry stays as the device had it: the recitation's introduction was read here.
    val current = decodePractice(this[MEMORIZATION])
    dropUnreadablePractice()
    this[MEMORIZATION] = Json.encodeToString(backup.memorization.toDevice(current))
    // A file made before the record leaves none, and the record starts again from the pages the file has.
    dropUnreadable()
    setOrRemove(HIFZ, backup.memorization.hifz?.toString())
    // A file of an app without the wird says nothing of it, so the device keeps its own.
    reading.wird?.let {
        val device = this[WIRD]
        dropUnreadableWird()
        val file = decodeWird(it.toString())
        // Of a record that cannot be read nobody knows what it counted: the file, maybe its own, is the closest to it.
        val known = if (device == null) WirdRecord() else decodeWird(device)
        val restored = if (known == null) file else file?.knowingTapsOf(known)
        this[WIRD] = restored?.takeIf { it != file }?.let(::encodeWird) ?: it.toString()
    }
    this[SHARING] = practiceJson.encodeToString(backup.sharing.toDevice())
    // Listening never opened is no entry at all: writing one would choose a surah the reader never chose.
    dropUnreadableListening()
    val listening = backup.listening.toDevice(favoritesOf(this))
    if (backup.listening.surah == null && listening == ListeningPreferences().toBackup().toDevice()) {
        remove(LISTENING_PREFERENCES)
    } else {
        this[LISTENING_PREFERENCES] = Json.encodeToString(listening)
    }
    // As with the voices: a file made before «الإذاعة» leaves the stars of the device.
    backup.listening.favoriteRadio?.let { setRadio(radioOf(this).copy(favorites = it.toSet())) }
}

private fun <T> MutablePreferences.setOrRemove(
    key: Preferences.Key<T>,
    value: T?,
) {
    if (value == null) remove(key) else this[key] = value
}

internal fun ListeningPreferences?.toBackup(): ListeningBackup {
    val saved = this ?: ListeningPreferences()
    return ListeningBackup(
        surah = this?.surah?.takeIf { it in 1..TOTAL_SURAHS },
        positions =
            saved.positions
                .filter { (surah, ayah) -> AyahKey.isValid(surah, ayah) }
                .mapKeys { (surah, _) -> surah.toString() },
        reciter = saved.reciter.takeIf(BackupIds::isReciter),
        speed = saved.speed.coerceIn(BackupLimits.MIN_SPEED, BackupLimits.MAX_SPEED),
        background =
            ListeningBackgroundBackup.entries.find { it.name == saved.background } ?: ListeningBackgroundBackup.SURAH,
        shuffle = ListeningShuffleBackup.entries.find { it.name == saved.shuffle } ?: ListeningShuffleBackup.OFF,
        favoriteReciters = saved.favoriteReciters.filter(BackupIds::isReciter),
        favoriteExcerpts = saved.favoriteExcerpts.filter(BackupIds::isReciter),
    )
}

/**
 * A file made before a voice could be starred says nothing of the stars, and the device keeps [stars], its own: emptied
 * here, they would go from the reader's account too.
 */
private fun ListeningBackup.toDevice(stars: ListeningFavorites = ListeningFavorites()) =
    ListeningPreferences(
        surah = surah ?: 1,
        positions = positions.mapKeys { (surah, _) -> surah.toInt() },
        reciter = reciter.orEmpty(),
        // The listening screen's own names (ListeningBackground), which the file writes in lower case.
        background = background.name,
        speed = speed,
        shuffle = (shuffle ?: ListeningShuffleBackup.OFF).name,
        favoriteReciters = favoriteReciters?.toSet() ?: stars.reciters,
        favoriteExcerpts = favoriteExcerpts?.toSet() ?: stars.excerpts,
    )

internal fun SharePreferences.toBackup() =
    SharingBackup(
        format = format.mappedTo<ShareFormatBackup>(),
        script = script.mappedTo<ShareScriptBackup>(),
        tafsir = tafsir?.takeIf(BackupIds::isBookSlug),
        imageTheme = imageTheme.mappedTo<ShareImageThemeBackup>(),
        showAppName = showAppName,
        link = link,
    )

private fun SharingBackup.toDevice() =
    SharePreferences(
        format = format.mappedTo<ShareFormat>(),
        script = script.mappedTo<ShareScript>(),
        tafsir = tafsir,
        imageTheme = imageTheme.mappedTo<ShareImageTheme>(),
        showAppName = showAppName,
        link = link,
    )

/** Sepia was the web's paper theme, since removed: an older file that names it opens light. */
private fun ThemeBackup.toDevice() =
    when (this) {
        ThemeBackup.SYSTEM -> ThemeMode.SYSTEM
        ThemeBackup.LIGHT, ThemeBackup.SEPIA -> ThemeMode.LIGHT
        ThemeBackup.DARK -> ThemeMode.DARK
    }
