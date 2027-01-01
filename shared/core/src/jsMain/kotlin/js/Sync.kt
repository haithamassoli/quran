@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.backup.AnnotationBackup
import com.haithamassoli.aywabayan.core.backup.BookmarkBackup
import com.haithamassoli.aywabayan.core.backup.SavedBackup
import com.haithamassoli.aywabayan.core.listening.ListeningFavorites
import com.haithamassoli.aywabayan.core.sync.SYNC_VERSION
import com.haithamassoli.aywabayan.core.sync.SyncAnswer
import com.haithamassoli.aywabayan.core.sync.SyncItem
import com.haithamassoli.aywabayan.core.sync.SyncLibrary
import com.haithamassoli.aywabayan.core.sync.SyncPosition
import com.haithamassoli.aywabayan.core.sync.SyncPractice
import com.haithamassoli.aywabayan.core.sync.SyncReceived
import com.haithamassoli.aywabayan.core.sync.SyncRecord
import com.haithamassoli.aywabayan.core.sync.SyncRequest
import com.haithamassoli.aywabayan.core.sync.SyncRows
import com.haithamassoli.aywabayan.core.sync.SyncSpace
import com.haithamassoli.aywabayan.core.sync.SyncState
import com.haithamassoli.aywabayan.core.sync.decodeSyncState
import com.haithamassoli.aywabayan.core.sync.encodeSyncState
import com.haithamassoli.aywabayan.core.sync.passageRows
import com.haithamassoli.aywabayan.core.sync.preparing
import com.haithamassoli.aywabayan.core.sync.received
import com.haithamassoli.aywabayan.core.sync.settled
import com.haithamassoli.aywabayan.core.sync.syncItem
import com.haithamassoli.aywabayan.core.sync.waiting
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import com.haithamassoli.aywabayan.core.sync.bookmarkIds as idsOfBookmarks

// The sync of the reader's data with their account (docs/internals/sync.md), for the web app: it keeps the stores and
// sends the requests, and what is compared and merged stays here. The data crosses in the backup's shapes, as JSON
// text.

// The server's validator refuses a `null` where a field may only be missing.
private val requestJson =
    Json {
        encodeDefaults = false
        explicitNulls = false
    }

/** The version of the rows' format, which every request names. */
@JsExport
fun syncVersion(): Int = SYNC_VERSION

/** What the browser holds of a space, as the sync compares it. */
@JsExport
class SyncHeld internal constructor(
    internal val rows: SyncRows,
    internal val record: SyncRecord? = null,
)

/** The space `library`, from a `SyncLibrary`: `{bookmarks: {id: BookmarkBackup}, saved: SavedBackup[]}`. */
@JsExport
fun heldLibrary(library: String): SyncHeld = SyncHeld(json.decodeFromString(SyncLibrary.serializer(), library).rows())

/** The space `passages`, from an `AnnotationBackup[]`. */
@JsExport
fun heldPassages(passages: String): SyncHeld =
    SyncHeld(passageRows(json.decodeFromString(ListSerializer(AnnotationBackup.serializer()), passages)))

/**
 * The space `record`; [practice] is a `SyncPractice`, [favorites] a `ListeningFavorites`, and [page] the one the reader
 * was on [at] that time.
 */
@JsExport
fun heldRecord(
    hifz: HifzBook,
    wird: WirdBook,
    practice: String,
    favorites: String,
    page: Int?,
    at: Double,
): SyncHeld {
    val position = page?.let { SyncPosition(it, at.toLong()) }
    val exercises = json.decodeFromString(SyncPractice.serializer(), practice)
    val voices = json.decodeFromString(ListeningFavorites.serializer(), favorites)
    val record = SyncRecord(hifz.record, wird.record, exercises, position, voices)
    return SyncHeld(record.rows(), record)
}

/** What the browser and the account last agreed on for one space (`SyncState`). It never changes: each step gives another. */
@JsExport
class SyncBook internal constructor(
    private val space: SyncSpace,
    private val state: SyncState,
) {
    /** The text to store beside the data. */
    fun stored(): String = encodeSyncState(state)

    /** Whether there is a push in it that was not answered. */
    val pending: Boolean get() = state.pending != null

    /** Whether the first meeting with the account is over (`SyncState.met`). */
    val met: Boolean get() = state.met

    /** With what changed here as its push, which goes by [id]; [last] as the page closes. Store it before sending. */
    fun preparing(
        held: SyncHeld,
        id: String,
        last: Boolean = false,
    ): SyncBook = SyncBook(space, state.preparing(held.rows, last) { id })

    fun waiting(held: SyncHeld): Boolean = state.waiting(held.rows)

    /** This space's part of the body of `sync:exchange`. */
    fun request(): String =
        requestJson.encodeToString(
            SyncRequest.serializer(),
            SyncRequest(space, state.cursor, state.epoch, state.pending),
        )

    /** What the server's [answer] for this space changes in what is [held] now. */
    fun received(
        held: SyncHeld,
        answer: String,
    ): SyncResult {
        val read = json.decodeFromString(SyncAnswer.serializer(), answer)
        return SyncResult(space, held, state.received(held.rows, read), read.limit)
    }
}

/** The state stored as [text]; a new one for `null` or a text no version wrote, which meets the account again. */
@JsExport
fun readSyncBook(
    space: String,
    text: String?,
): SyncBook = SyncBook(SyncSpace.valueOf(space.uppercase()), text?.let(::decodeSyncState) ?: SyncState())

/** A changed row as the web app writes it: one of the three values, or none for a deleted row. */
@Serializable
private data class ChangedItem(
    val type: String,
    val id: String? = null,
    val ayah: String? = null,
    val source: String? = null,
    val note: Boolean = false,
    val bookmark: BookmarkBackup? = null,
    val saved: SavedBackup? = null,
    val passage: AnnotationBackup? = null,
)

private fun SyncItem.changed() =
    when (this) {
        is SyncItem.Bookmark -> ChangedItem("bookmark", id = id, bookmark = value)
        is SyncItem.Saved -> ChangedItem("saved", ayah = ayah, source = source, note = note, saved = value)
        is SyncItem.Passage -> ChangedItem("passage", id = id, passage = value)
    }

/** What an answer changes: write it and the state that [settled] gives together, or neither. */
@JsExport
class SyncResult internal constructor(
    private val space: SyncSpace,
    held: SyncHeld,
    private val received: SyncReceived,
    /** Why the server took nothing of what was sent, `full` or `too-large`; it is not to be sent again at once. */
    val limit: String?,
) {
    /** The server has more rows to ask for. */
    val more: Boolean get() = received.more

    private val before = held.record
    private val after = before?.with(received.changes)

    /** The changed rows of `library` and `passages`: `{type, id, ayah, source, note, bookmark, saved, passage}[]`. */
    fun items(): String {
        val items = received.changes.mapNotNull { (key, value) -> syncItem(key, value)?.changed() }
        return json.encodeToString(ListSerializer(ChangedItem.serializer()), items)
    }

    /** The parts of the `record` that changed; `null` for one that did not. */
    val hifz: HifzBook? get() = after?.hifz?.takeIf { it != before?.hifz }?.let(::HifzBook)
    val wird: WirdBook? get() = after?.wird?.takeIf { it != before?.wird }?.let(::WirdBook)
    val practice: String?
        get() =
            after
                ?.practice
                ?.takeIf { it != before?.practice }
                ?.let { json.encodeToString(SyncPractice.serializer(), it) }
    val favorites: String?
        get() =
            after
                ?.favorites
                ?.takeIf { it != before?.favorites }
                ?.let { json.encodeToString(ListeningFavorites.serializer(), it) }
    val page: Int? get() = moved?.page
    val at: Double? get() = moved?.at?.toDouble()
    private val moved get() = after?.position?.takeIf { it != before?.position }

    /** The state to store, once the data with the changes was read again as [held]. */
    fun settled(held: SyncHeld): SyncBook = SyncBook(space, received.settled(held.rows))
}

/**
 * The id of each bookmark, by the [colors] and the [names] in the order of the list and the ids they have already
 * (`bookmarkIds`).
 */
@JsExport
fun bookmarkIds(
    colors: Array<String>,
    names: Array<String?>,
    known: Array<String?>,
    newId: () -> String,
): Array<String> = idsOfBookmarks(colors.zip(names), known.asList(), newId).toTypedArray()
