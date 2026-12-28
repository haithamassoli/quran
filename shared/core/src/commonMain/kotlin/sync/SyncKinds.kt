package com.haithamassoli.aywabayan.core.sync

import com.haithamassoli.aywabayan.core.backup.AnnotationBackup
import com.haithamassoli.aywabayan.core.backup.BookmarkBackup
import com.haithamassoli.aywabayan.core.backup.PageResultBackup
import com.haithamassoli.aywabayan.core.backup.ReportBackup
import com.haithamassoli.aywabayan.core.backup.SavedBackup
import com.haithamassoli.aywabayan.core.backup.WordMarkBackup
import com.haithamassoli.aywabayan.core.hifz.HifzPair
import com.haithamassoli.aywabayan.core.hifz.HifzSavedTest
import com.haithamassoli.aywabayan.core.hifz.HifzTest
import com.haithamassoli.aywabayan.core.hifz.HifzUnit
import com.haithamassoli.aywabayan.core.hifz.activeDays
import com.haithamassoli.aywabayan.core.wird.WirdFinished
import com.haithamassoli.aywabayan.core.wird.WirdKhatma
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonElement

/** The two versions of a row changed on both sides, at least one of them not `null`. */
internal class MergeSides(
    /** Both sides are known to have the row for themselves, not from one backup file ([SyncState.met]). */
    val met: Boolean,
    val base: JsonElement?,
    val local: JsonElement?,
    val remote: JsonElement?,
)

/** What a merge leaves of the row, and the [others] it writes besides. */
internal class Merge(
    val value: JsonElement?,
    val others: Map<String, JsonElement> = emptyMap(),
)

/**
 * One kind of row: how its value reads, and what is left of two changes to it.
 *
 * @param both the merge of two values. The rule for a deleted one is the same for every kind: what was written survives
 *   what was deleted elsewhere, since a reader can delete again and cannot write again.
 */
internal class SyncKind<T : Any>(
    val prefix: String,
    private val serializer: KSerializer<T>,
    val keepsBase: Boolean = false,
    /** What the reader never touched, such as a bookmark every install begins with: it does not undo a deletion. */
    private val untouched: (T) -> Boolean = { false },
    private val both: Both<T>.() -> T,
) {
    class Both<T>(
        val key: String,
        val met: Boolean,
        val base: T?,
        val local: T,
        val remote: T,
        /** The other rows as they are now, for a kind that has to look at them. */
        val here: SyncRows,
    ) {
        val others = mutableMapOf<String, JsonElement>()
    }

    fun decode(value: JsonElement): T = syncJson.decodeFromJsonElement(serializer, value)

    fun encode(value: T): JsonElement = syncJson.encodeToJsonElement(serializer, value)

    /** The value in [text] as this version writes it; throws for one it cannot read. */
    fun normalized(text: String): JsonElement = encode(syncJson.decodeFromString(serializer, text))

    fun merge(
        key: String,
        sides: MergeSides,
        here: SyncRows,
    ): Merge {
        val local = sides.local?.let(::decode)
        val remote = sides.remote?.let(::decode)
        return when {
            local == null -> {
                Merge(sides.remote)
            }

            remote == null -> {
                Merge(sides.local.takeUnless { !sides.met && untouched(local) })
            }

            else -> {
                val two = Both(key, sides.met, sides.base?.let(::decode), local, remote, here)
                Merge(encode(two.both()), two.others)
            }
        }
    }
}

internal object Kinds {
    val bookmark =
        SyncKind("bookmark/", BookmarkBackup.serializer(), keepsBase = true, { it.placed == null && it.name == null }) {
            mergedBookmark()
        }
    val star = SyncKind("star/", SavedBackup.serializer()) { if (local.updatedAt > remote.updatedAt) local else remote }
    val note = SyncKind("note/", SavedBackup.serializer()) { mergedNote() }
    val passage = SyncKind("passage/", AnnotationBackup.serializer()) { mergedPassage() }
    val position = SyncKind("position", SyncPosition.serializer()) { if (local.at > remote.at) local else remote }

    val hifzPlan = SyncKind("hifz/plan", HifzPlanRow.serializer(), keepsBase = true) { mergedPlan() }
    val hifzDay = SyncKind("hifz/day", HifzDayRow.serializer()) { mergedHifzDay() }
    val hifzActive = SyncKind("hifz/active", ListSerializer(Int.serializer())) { activeDays(local + remote) }
    val hifzUnit = SyncKind("hifz/unit/", HifzUnit.serializer()) { mergedUnit() }
    val hifzTest = SyncKind("hifz/test/", HifzTest.serializer()) { local }
    val hifzPair = SyncKind("hifz/pair/", HifzPair.serializer()) { if (local.at > remote.at) local else remote }
    val hifzSaved =
        SyncKind("hifz/saved/", HifzSavedTest.serializer()) { if (local.at > remote.at) local else remote }

    val wirdGoals = SyncKind("wird/goals", WirdGoalsRow.serializer(), keepsBase = true) { mergedGoals() }
    val wirdKhatma = SyncKind("wird/khatma", WirdKhatma.serializer(), keepsBase = true) { mergedKhatma() }
    val wirdFinished =
        SyncKind("wird/finished", ListSerializer(WirdFinished.serializer())) { finished(local + remote) }
    val wirdDay = SyncKind("wird/day/", WirdDayRow.serializer(), keepsBase = true) { mergedWirdDay() }

    val mark = SyncKind("mark/", WordMarkBackup.serializer()) { if (met) local else remote }
    val comparison = SyncKind("comparison/", String.serializer()) { joined(remote, local) }
    val page = SyncKind("page/", PageResultBackup.serializer()) { if (local.at > remote.at) local else remote }
    val report = SyncKind("report/", ReportBackup.serializer()) { local }
    val review = SyncKind("review/", ReviewRow.serializer()) { mergedReview() }

    // A row for each star: one given on a device and one taken on another both stand.
    val favoriteReciter = SyncKind("favorite/reciter/", Boolean.serializer()) { local }
    val favoriteExcerpt = SyncKind("favorite/excerpt/", Boolean.serializer()) { local }

    private val all: List<SyncKind<*>> =
        listOf(
            bookmark,
            star,
            note,
            passage,
            position,
            hifzPlan,
            hifzDay,
            hifzActive,
            hifzUnit,
            hifzTest,
            hifzPair,
            hifzSaved,
            wirdGoals,
            wirdKhatma,
            wirdFinished,
            wirdDay,
            mark,
            comparison,
            page,
            report,
            review,
            favoriteReciter,
            favoriteExcerpt,
        )

    fun of(key: String): SyncKind<*>? =
        all.firstOrNull { if (it.prefix.endsWith('/')) key.startsWith(it.prefix) else key == it.prefix }
}

internal fun keepsBase(key: String): Boolean = Kinds.of(key)?.keepsBase == true

/** The value as this version writes it; `null` for a row it has no place for. */
internal fun readRow(
    key: String,
    text: String,
): JsonElement? =
    try {
        Kinds.of(key)?.normalized(text)
    } catch (_: IllegalArgumentException) {
        // SerializationException is one.
        null
    }

internal fun merged(
    key: String,
    sides: MergeSides,
    here: SyncRows,
): Merge = Kinds.of(key)?.merge(key, sides, here) ?: Merge(sides.remote)
