package com.haithamassoli.aywabayan.data.backup

import androidx.datastore.preferences.core.Preferences
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.backup.AnnotationBackup
import com.haithamassoli.aywabayan.core.backup.Backup
import com.haithamassoli.aywabayan.core.backup.BackupIds
import com.haithamassoli.aywabayan.core.backup.BackupLimits
import com.haithamassoli.aywabayan.core.backup.BackupPlatform
import com.haithamassoli.aywabayan.core.backup.BookmarkBackup
import com.haithamassoli.aywabayan.core.backup.BookmarkColorBackup
import com.haithamassoli.aywabayan.core.backup.BookmarkPlacementBackup
import com.haithamassoli.aywabayan.core.backup.DisplayBackup
import com.haithamassoli.aywabayan.core.backup.DownloadsBackup
import com.haithamassoli.aywabayan.core.backup.MAX_HISTORY
import com.haithamassoli.aywabayan.core.backup.OrnamentsBackup
import com.haithamassoli.aywabayan.core.backup.PageModeBackup
import com.haithamassoli.aywabayan.core.backup.ReadingBackup
import com.haithamassoli.aywabayan.core.backup.ReadingSessionBackup
import com.haithamassoli.aywabayan.core.backup.SavedBackup
import com.haithamassoli.aywabayan.core.backup.TajweedFocusBackup
import com.haithamassoli.aywabayan.core.backup.ThemeBackup
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.toJson
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.data.db.AYAH_SOURCE
import com.haithamassoli.aywabayan.data.db.BookmarkEntity
import com.haithamassoli.aywabayan.data.db.ReadingSessionEntity
import com.haithamassoli.aywabayan.data.db.SavedAyahEntity
import com.haithamassoli.aywabayan.data.db.TafsirAnnotationEntity
import com.haithamassoli.aywabayan.data.hifz.hifzOf
import com.haithamassoli.aywabayan.data.listening.listeningOf
import com.haithamassoli.aywabayan.data.settings.BLACK_BACKGROUND
import com.haithamassoli.aywabayan.data.settings.COMPACT_SPREAD
import com.haithamassoli.aywabayan.data.settings.CREAM_BACKGROUND
import com.haithamassoli.aywabayan.data.settings.LAST_PAGE
import com.haithamassoli.aywabayan.data.settings.MEMORIZATION
import com.haithamassoli.aywabayan.data.settings.ORNAMENT_STYLE
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.data.settings.SHARING
import com.haithamassoli.aywabayan.data.settings.SIMILAR_EVERYWHERE
import com.haithamassoli.aywabayan.data.settings.SIMILAR_MARKS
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
import com.haithamassoli.aywabayan.data.settings.decodeSharing
import com.haithamassoli.aywabayan.data.settings.keepAwakeOf
import com.haithamassoli.aywabayan.data.settings.pageModeOf
import com.haithamassoli.aywabayan.data.settings.tafsirSelectionOf
import com.haithamassoli.aywabayan.data.wird.wirdOf

/**
 * The reader's data as this device keeps it: the rows of the database and the settings file. [toBackup] and
 * [toDevice] map it to the portable [Backup] and back, field by field, keeping what each side lacks out of the
 * other: a native row the file cannot hold is left out of an export (an app wrote it, but no app reads it), and an
 * import keeps the device's own entries the file never carries (tips, prompts, open sessions, «recitationIntroduced»).
 */
internal class DeviceData(
    val bookmarks: List<BookmarkEntity>,
    val saved: List<SavedAyahEntity>,
    val annotations: List<TafsirAnnotationEntity>,
    /** Most recently read first. */
    val sessions: List<ReadingSessionEntity>,
    val preferences: Preferences,
)

/** The rows that replace the database's on an import, in the order to insert them. */
internal class DeviceRows(
    val bookmarks: List<BookmarkEntity>,
    val saved: List<SavedAyahEntity>,
    val annotations: List<TafsirAnnotationEntity>,
    /** Oldest first. */
    val sessions: List<ReadingSessionEntity>,
)

/**
 * The backup of [this] data, made at [now] on [platform]. [pageOf] gives a bookmarked ayah's page (bookmarks do not
 * keep one, the file must). [downloads] are the books and reciters fully on the device.
 */
internal suspend fun DeviceData.toBackup(
    platform: BackupPlatform,
    now: Long,
    downloads: DownloadsBackup,
    pageOf: suspend (AyahKey) -> Int,
): Backup {
    val memorization = decodePractice(preferences[MEMORIZATION])
    return Backup(
        exportedAt = now,
        source = platform,
        bookmarks = bookmarks.mapNotNull { it.toBackup(pageOf) },
        saved = saved.mapNotNull { it.toBackup() },
        annotations = annotations.mapNotNull { it.toBackup() },
        reading =
            ReadingBackup(
                lastPage = preferences[LAST_PAGE]?.takeIf(Mushaf::isValidPage),
                mode = pageModeOf(preferences).mappedTo<PageModeBackup>(),
                history =
                    sessions
                        .filter { Mushaf.isValidPage(it.startPage) && Mushaf.isValidPage(it.page) && it.updatedAt > 0 }
                        .take(MAX_HISTORY)
                        .map { ReadingSessionBackup(it.startPage, it.page, it.updatedAt) },
                // Left out when there is none, or none that can be read: a file never empties the record it is opened on.
                wird = wirdOf(preferences).takeIf { it != WirdRecord() }?.toJson(),
            ),
        memorization = memorization.toBackup(hifzOf(preferences)),
        listening = listeningOf(preferences).toBackup(),
        display =
            DisplayBackup(
                theme = ThemeMode.fromId(preferences[THEME_MODE]).mappedTo<ThemeBackup>(),
                blackBackground = preferences[BLACK_BACKGROUND] ?: false,
                whiteBackground = preferences[WHITE_BACKGROUND] ?: false,
                creamBackground = preferences[CREAM_BACKGROUND] ?: false,
                ornaments = OrnamentStyle.fromId(preferences[ORNAMENT_STYLE]).mappedTo<OrnamentsBackup>(),
                tajweedFocus = TajweedFocus.fromId(preferences[TAJWEED_FOCUS]).mappedTo<TajweedFocusBackup>(),
                topicSections = preferences[TOPIC_SECTIONS] ?: false,
                similarMarks = preferences[SIMILAR_MARKS] ?: false,
                similarEverywhere = preferences[SIMILAR_EVERYWHERE] ?: false,
                textMushafScale =
                    (preferences[TEXT_MUSHAF_SCALE] ?: 1f).coerceIn(
                        BackupLimits.MIN_SCALE,
                        BackupLimits.MAX_SCALE,
                    ),
                tafsirTextScale =
                    (preferences[TAFSIR_TEXT_SCALE] ?: 1f).coerceIn(
                        BackupLimits.MIN_SCALE,
                        BackupLimits.MAX_SCALE,
                    ),
                verticalScroll = preferences[VERTICAL_SCROLL] ?: false,
                compactSpread = preferences[COMPACT_SPREAD] ?: false,
                keepAwake = keepAwakeOf(preferences),
                tafsirSelection = tafsirSelectionOf(preferences)?.distinct(),
            ),
        sharing = decodeSharing(preferences[SHARING]).toBackup(),
        downloads = downloads,
    )
}

/** The rows that replace the database's on an import of [backup]. */
internal fun Backup.toRows(): DeviceRows =
    DeviceRows(
        bookmarks =
            bookmarks.map { bookmark ->
                val placed = bookmark.placed
                val key = placed?.let { AyahKey.parse(it.ayah) }
                BookmarkEntity(
                    name = bookmark.name?.takeIf { it.isNotBlank() },
                    color = bookmark.color.mappedTo<BookmarkColor>().storageId,
                    surah = key?.surah,
                    ayah = key?.ayah,
                    placedAt = placed?.at,
                    source = placed?.source,
                )
            },
        saved =
            saved.map { entry ->
                val key = AyahKey.parse(entry.ayah)!!
                SavedAyahEntity(
                    surah = key.surah,
                    ayah = key.ayah,
                    isNote = entry.note != null,
                    page = entry.page,
                    updatedAt = entry.updatedAt,
                    note = entry.note?.trim(),
                    source = entry.source ?: AYAH_SOURCE,
                )
            },
        annotations =
            annotations.map {
                val key = AyahKey.parse(it.ayah)!!
                TafsirAnnotationEntity(
                    id = it.id,
                    surah = key.surah,
                    ayah = key.ayah,
                    page = it.page,
                    source = it.source,
                    segment = it.segment,
                    segmentCount = it.count,
                    quote = it.quote,
                    quoteKey = it.quoteKey,
                    beforeKey = it.beforeKey,
                    afterKey = it.afterKey,
                    color = it.color,
                    note = it.note,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt,
                )
            },
        sessions = reading.history.reversed().map { ReadingSessionEntity(0, it.startPage, it.page, it.updatedAt) },
    )

private suspend fun BookmarkEntity.toBackup(pageOf: suspend (AyahKey) -> Int): BookmarkBackup? {
    val color = BookmarkColor.fromStorageId(color) ?: return null
    val key = if (surah != null && ayah != null) AyahKey.of(surah, ayah) else null
    val placement =
        if (key != null && placedAt != null && placedAt > 0) {
            BookmarkPlacementBackup(key.toString(), source?.takeIf(BackupIds::isSource), pageOf(key), placedAt)
        } else {
            null
        }
    return BookmarkBackup(
        name
            ?.takeIf {
                it.isNotBlank()
            }?.take(BackupLimits.MAX_NAME),
        color.mappedTo<BookmarkColorBackup>(),
        placement,
    )
}

private fun SavedAyahEntity.toBackup(): SavedBackup? {
    val key = AyahKey.of(surah, ayah) ?: return null
    val source = source.takeIf { it != AYAH_SOURCE }
    val text = note?.takeIf { isNote && it.isNotBlank() }
    val known = source == null || BackupIds.isSource(source)
    val complete = Mushaf.isValidPage(page) && updatedAt > 0 && (!isNote || text != null)
    return SavedBackup(key.toString(), source, page, updatedAt, text).takeIf { known && complete }
}

private fun TafsirAnnotationEntity.toBackup(): AnnotationBackup? {
    val key = AyahKey.of(surah, ayah) ?: return null
    val color = AnnotationColor.fromId(color)?.id
    val anchored = Mushaf.isValidPage(page) && BackupIds.isSource(source) && quoteKey.isNotEmpty()
    val placed = segment >= 0 && segmentCount >= 1 && createdAt > 0 && updatedAt > 0
    val marked = color != null || !note.isNullOrBlank()
    return AnnotationBackup(
        id = id,
        ayah = key.toString(),
        source = source,
        page = page,
        segment = segment,
        count = segmentCount,
        quote = quote,
        quoteKey = quoteKey,
        beforeKey = beforeKey,
        afterKey = afterKey,
        color = color,
        note = note,
        createdAt = createdAt,
        updatedAt = updatedAt,
    ).takeIf { anchored && placed && marked }
}

/** The same choice on the other side: the two enums share their names, which the file then writes in lower case. */
internal inline fun <reified T : Enum<T>> Enum<*>.mappedTo(): T = enumValueOf(name)
