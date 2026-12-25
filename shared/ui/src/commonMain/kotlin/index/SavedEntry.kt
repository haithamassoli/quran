package com.haithamassoli.aywabayan.ui.index

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotation
import com.haithamassoli.aywabayan.data.saved.SavedAyah
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** A row of «المفضلة» or of «الملاحظات». */
internal sealed interface SavedEntry {
    val key: AyahKey
    val page: Int
    val updatedAt: Instant
    val note: String?

    /** The tafsir it is about; `null` for the ayah itself. */
    val source: String?

    /** What tells two rows apart: an ayah's star and note, and those of each of its tafsirs, are rows of their own. */
    val rowKey: String

    /** The star or the note of an ayah, or of a whole tafsir of it. */
    data class Mark(
        val saved: SavedAyah,
    ) : SavedEntry {
        override val key get() = saved.key
        override val page get() = saved.page
        override val updatedAt get() = saved.updatedAt
        override val note get() = saved.note
        override val source get() = saved.source
        override val rowKey get() = "$key:${source.orEmpty()}"
    }

    /** The note on a passage of a tafsir. */
    data class Passage(
        val annotation: TafsirAnnotation,
    ) : SavedEntry {
        override val key get() = annotation.key
        override val page get() = annotation.page
        override val updatedAt get() = annotation.updatedAt
        override val note get() = annotation.note
        override val source get() = annotation.source
        override val rowKey get() = "passage:${annotation.id}"
    }
}

/**
 * Every note the reader has written, the newest first: those of the ayahs and of their tafsirs ([saved]), and those on
 * passages of the tafsirs ([annotations], of which a highlight without a note is none). «التظليلات» lists the passages
 * too; a reader who looks for a note need not remember which way they wrote it.
 */
internal fun allNotes(
    saved: List<SavedAyah>,
    annotations: List<TafsirAnnotation>,
): List<SavedEntry> =
    (saved.map(SavedEntry::Mark) + annotations.filter { it.note != null }.map(SavedEntry::Passage))
        .sortedByDescending { it.updatedAt }

/** Bucket by local calendar day, not a rolling 24 hours. [entries] come newest first, and stay so within each day. */
internal fun savedGroups(
    entries: List<SavedEntry>,
    pages: Boolean,
    zone: TimeZone,
): Map<Int, List<SavedEntry>> =
    if (pages) {
        entries.sortedBy { it.key }.groupBy { it.page }
    } else {
        entries.groupBy {
            it.updatedAt
                .toLocalDateTime(zone)
                .date
                .toEpochDays()
                .toInt()
        }
    }
