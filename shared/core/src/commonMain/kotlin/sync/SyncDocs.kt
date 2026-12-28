package com.haithamassoli.aywabayan.core.sync

import com.haithamassoli.aywabayan.core.backup.AnnotationBackup
import com.haithamassoli.aywabayan.core.backup.BookmarkBackup
import com.haithamassoli.aywabayan.core.backup.PageResultBackup
import com.haithamassoli.aywabayan.core.backup.ReportBackup
import com.haithamassoli.aywabayan.core.backup.ReviewBackup
import com.haithamassoli.aywabayan.core.backup.SavedBackup
import com.haithamassoli.aywabayan.core.backup.WordMarkBackup
import com.haithamassoli.aywabayan.core.hifz.HifzDay
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.listening.ListeningFavorites
import com.haithamassoli.aywabayan.core.wird.WirdDay
import com.haithamassoli.aywabayan.core.wird.WirdGoal
import com.haithamassoli.aywabayan.core.wird.WirdNow
import com.haithamassoli.aywabayan.core.wird.WirdPause
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

// The reader's data as rows, and rows back into the data. The values are the backup's own: portable, and checked there.

/** Where the reader stopped, and when they were there. */
@Serializable
data class SyncPosition(
    val page: Int,
    val at: Long,
)

@Serializable
internal data class HifzPlanRow(
    val plan: HifzPlan = HifzPlan(),
    val started: Boolean = false,
)

@Serializable
internal data class HifzDayRow(
    val day: HifzDay? = null,
    val sweep: Int = 0,
)

@Serializable
internal data class WirdGoalsRow(
    val reading: List<WirdGoal> = emptyList(),
    val tafsir: List<WirdGoal> = emptyList(),
    val khatmaDays: List<WirdGoal> = emptyList(),
    val surahs: Map<Int, List<WirdGoal>> = emptyMap(),
    val pauses: List<WirdPause> = emptyList(),
)

/** [now] only for the latest day, whose pages are still told apart. */
@Serializable
internal data class WirdDayRow(
    val read: WirdDay,
    val now: WirdNow? = null,
)

/** The review queue of one ayah. A word is its number, 0 the whole ayah. */
@Serializable
internal data class ReviewRow(
    val peeks: Map<Int, Int> = emptyMap(),
    val retries: Int = 0,
    val confirmed: List<Int> = emptyList(),
    val mastered: Boolean = false,
)

/** What the exercises left, apart from their options, which stay on each device. */
@Serializable
data class SyncPractice(
    val marks: Map<String, WordMarkBackup> = emptyMap(),
    val comparisons: Map<String, String> = emptyMap(),
    val pages: List<PageResultBackup> = emptyList(),
    val reports: List<ReportBackup> = emptyList(),
    val review: ReviewBackup = ReviewBackup(emptyMap(), emptyMap(), emptyList(), emptyList()),
)

/** The [SyncSpace.LIBRARY] a device holds. A bookmark goes by an id of its own ([bookmarkIds]). */
@Serializable
data class SyncLibrary(
    val bookmarks: Map<String, BookmarkBackup> = emptyMap(),
    val saved: List<SavedBackup> = emptyList(),
) {
    fun rows(): SyncRows =
        buildMap {
            for ((id, bookmark) in bookmarks) put(Kinds.bookmark, id, bookmark)
            for (entry in saved) put(if (entry.note == null) Kinds.star else Kinds.note, savedId(entry), entry)
        }
}

/** `2:255`, or `2:255|muyassar` for a tafsir of it. */
fun savedId(entry: SavedBackup): String = entry.ayah + entry.source?.let { "|$it" }.orEmpty()

/** The [SyncSpace.PASSAGES] a device holds. */
fun passageRows(passages: List<AnnotationBackup>): SyncRows =
    buildMap { for (passage in passages) put(Kinds.passage, passage.id, passage) }

/** What a changed row of the library or of the passages is now: one of the four, or nothing for a deleted one. */
sealed interface SyncItem {
    data class Bookmark(
        val id: String,
        val value: BookmarkBackup?,
    ) : SyncItem

    /** [ayah] and [source] name the row, also when [value] says it is gone. */
    data class Saved(
        val ayah: String,
        val source: String?,
        val note: Boolean,
        val value: SavedBackup?,
    ) : SyncItem

    data class Passage(
        val id: String,
        val value: AnnotationBackup?,
    ) : SyncItem
}

fun syncItem(
    key: String,
    value: JsonElement?,
): SyncItem? {
    fun saved(kind: SyncKind<SavedBackup>): SyncItem {
        val id = key.removePrefix(kind.prefix)
        val source = id.substringAfter('|', "").ifEmpty { null }
        return SyncItem.Saved(id.substringBefore('|'), source, kind === Kinds.note, value?.let(kind::decode))
    }
    return when (Kinds.of(key)) {
        Kinds.bookmark -> {
            SyncItem.Bookmark(key.removePrefix(Kinds.bookmark.prefix), value?.let(Kinds.bookmark::decode))
        }

        Kinds.star -> {
            saved(Kinds.star)
        }

        Kinds.note -> {
            saved(Kinds.note)
        }

        Kinds.passage -> {
            SyncItem.Passage(key.removePrefix(Kinds.passage.prefix), value?.let(Kinds.passage::decode))
        }

        else -> {
            null
        }
    }
}

/**
 * The [SyncSpace.RECORD] a device holds. For a record its app cannot read, the app gives an empty one **and** forgets its
 * [SyncState]: it then meets the account as a new device does, and gets back what was lost instead of deleting it there.
 */
@Serializable
data class SyncRecord(
    val hifz: HifzRecord = HifzRecord(),
    val wird: WirdRecord = WirdRecord(),
    val practice: SyncPractice = SyncPractice(),
    val position: SyncPosition? = null,
    val favorites: ListeningFavorites = ListeningFavorites(),
) {
    fun rows(): SyncRows =
        buildMap {
            rowsOf(hifz)
            rowsOf(wird)
            rowsOf(practice)
            rowsOf(favorites)
            position?.let { put(Kinds.position, "", it) }
        }

    /** With the rows in [changes] as they say. */
    fun with(changes: Map<String, JsonElement?>): SyncRecord =
        if (changes.isEmpty()) {
            this
        } else {
            SyncRecord(
                hifz = hifz.changed(changes),
                wird = wird.changed(changes),
                practice = practice.changed(changes),
                position = changes[Kinds.position.prefix]?.let(Kinds.position::decode) ?: position,
                favorites = favorites.changed(changes),
            )
        }
}

/**
 * The id of each of a device's bookmarks, given their colours and names in the order of its list and the ids they have.
 *
 * A new id comes from the bookmark itself. Two phones that never met hold the same four the app came with, and after a
 * backup carried from one to the other the same named ones too: the account would otherwise get each of them twice.
 */
fun bookmarkIds(
    bookmarks: List<Pair<String, String?>>,
    known: List<String?>,
    newId: () -> String,
): List<String> {
    val taken = known.filterNotNull().toMutableSet()
    return bookmarks.mapIndexed { index, (color, name) ->
        val own = if (name == null) color else "$color-${fingerprint(JsonPrimitive(name))}"
        known.getOrNull(index) ?: (own.takeIf { it !in taken } ?: newId()).also(taken::add)
    }
}
