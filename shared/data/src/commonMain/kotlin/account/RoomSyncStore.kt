package com.haithamassoli.aywabayan.data.account

import androidx.room3.withWriteTransaction
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.backup.BookmarkBackup
import com.haithamassoli.aywabayan.core.sync.SyncItem
import com.haithamassoli.aywabayan.core.sync.SyncLibrary
import com.haithamassoli.aywabayan.core.sync.SyncRows
import com.haithamassoli.aywabayan.core.sync.SyncSpace
import com.haithamassoli.aywabayan.core.sync.SyncState
import com.haithamassoli.aywabayan.core.sync.bookmarkIds
import com.haithamassoli.aywabayan.core.sync.decodeSyncState
import com.haithamassoli.aywabayan.core.sync.encodeSyncState
import com.haithamassoli.aywabayan.core.sync.passageRows
import com.haithamassoli.aywabayan.core.sync.syncItem
import com.haithamassoli.aywabayan.data.backup.toBackup
import com.haithamassoli.aywabayan.data.backup.toEntity
import com.haithamassoli.aywabayan.data.bookmarks.DEFAULT_BOOKMARKS
import com.haithamassoli.aywabayan.data.db.AYAH_SOURCE
import com.haithamassoli.aywabayan.data.db.AyWaBayanDatabase
import com.haithamassoli.aywabayan.data.db.BookmarkEntity
import com.haithamassoli.aywabayan.data.db.SyncStateEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonElement
import kotlin.uuid.Uuid

/** The two spaces in the database: each with its own state, in the same transaction as its rows. */
internal abstract class RoomSyncStore(
    protected val database: AyWaBayanDatabase,
    final override val space: SyncSpace,
    private vararg val tables: String,
) : SyncStore {
    private val states get() = database.syncDao()

    override val changes: Flow<Unit>
        get() = database.invalidationTracker.createFlow(*tables, emitInitialState = false).map { }

    override suspend fun account(): String? = states.get(space.name)?.account

    override suspend fun <T> transaction(
        account: String,
        block: suspend SyncTransaction.() -> T,
    ): T = database.withWriteTransaction { Transaction(account).block() }

    override suspend fun forget() = states.remove(space.name)

    override suspend fun erase() = database.withWriteTransaction { empty() }

    private suspend fun empty() {
        clear()
        states.remove(space.name)
    }

    protected abstract suspend fun rows(): SyncRows

    protected abstract suspend fun write(item: SyncItem)

    protected abstract suspend fun clear()

    private inner class Transaction(
        private val account: String,
    ) : SyncTransaction {
        override suspend fun held(): SyncRows = rows()

        override suspend fun state(): SyncState =
            states.get(space.name)?.takeIf { it.account == account }?.let { decodeSyncState(it.state) } ?: SyncState()

        override suspend fun write(state: SyncState) =
            states.save(SyncStateEntity(space.name, account, encodeSyncState(state)))

        override suspend fun write(changes: Map<String, JsonElement?>) {
            for ((key, value) in changes) syncItem(key, value)?.let { write(it) }
        }

        override suspend fun erase() = empty()
    }
}

/** The bookmarks, the stars and the notes. */
internal class LibrarySyncStore(
    database: AyWaBayanDatabase,
    /** A bookmark does not keep its page, and the web needs it. */
    private val pageOf: suspend (AyahKey) -> Int,
) : RoomSyncStore(database, SyncSpace.LIBRARY, "bookmarks", "saved_ayahs") {
    private val rows get() = database.backupDao()

    override suspend fun rows(): SyncRows =
        SyncLibrary(
            bookmarks = named().mapNotNull { it.asRow() }.toMap(),
            saved = rows.saved().mapNotNull { it.toBackup() },
        ).rows()

    private suspend fun BookmarkEntity.asRow(): Pair<String, BookmarkBackup>? =
        toBackup(pageOf)?.let { uid.orEmpty() to it }

    /** The bookmarks, each with the id it goes by in the account: given here, the first time one is seen. */
    private suspend fun named(): List<BookmarkEntity> {
        val all = rows.bookmarks()
        if (all.none { it.uid == null }) return all
        val ids = bookmarkIds(all.map { it.color to it.name }, all.map { it.uid }) { Uuid.random().toHexString() }
        return all.zip(ids) { bookmark, id ->
            if (bookmark.uid == null) database.syncDao().identify(bookmark.id, id)
            bookmark.copy(uid = id)
        }
    }

    override suspend fun write(item: SyncItem) {
        when (item) {
            is SyncItem.Bookmark -> {
                val id = rows.bookmarks().find { it.uid == item.id }?.id
                val value = item.value?.toEntity()?.copy(id = id ?: 0, uid = item.id)
                if (value != null) {
                    database.syncDao().save(value)
                } else if (id != null) {
                    database.bookmarkDao().delete(id)
                }
            }

            is SyncItem.Saved -> {
                val value = item.value
                val key = AyahKey.parse(item.ayah) ?: return
                if (value != null) {
                    database.savedAyahDao().save(value.toEntity())
                } else {
                    database.savedAyahDao().remove(key.surah, key.ayah, item.note, item.source ?: AYAH_SOURCE)
                }
            }

            // Of the other space, which has a store of its own.
            is SyncItem.Passage -> {}
        }
    }

    override suspend fun clear() {
        rows.clearBookmarks()
        rows.clearSaved()
        rows.insertBookmarks(DEFAULT_BOOKMARKS.map { BookmarkEntity(color = it.storageId) })
    }
}

/** The highlights and the notes on passages of the tafsirs. */
internal class PassageSyncStore(
    database: AyWaBayanDatabase,
) : RoomSyncStore(database, SyncSpace.PASSAGES, "tafsir_annotations") {
    override suspend fun rows(): SyncRows = passageRows(database.backupDao().annotations().mapNotNull { it.toBackup() })

    override suspend fun write(item: SyncItem) {
        if (item !is SyncItem.Passage) return
        val value = item.value
        val passages = database.tafsirAnnotationDao()
        if (value != null) passages.save(value.toEntity()) else passages.remove(item.id)
    }

    override suspend fun clear() = database.backupDao().clearAnnotations()
}
