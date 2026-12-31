package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.SQLiteConnection
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.data.sqlite.ReadOnlyDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The per-tafsir `.db` files in the app's private storage, each a standalone SQLite database at
 * `{directory}/{slug}.db`, read through the same [ReadOnlyDatabase] as the pack databases.
 *
 * Each book has one lock that covers a whole read (opening the connection included) and every change to its
 * file. So a deletion or replacement waits for the read in progress, closes the cached connection, and changes
 * the file before the next read can open it again; a reader never uses a connection that was closed under it,
 * and never caches one to a file that is about to go. Books do not wait for each other.
 */
internal class DownloadedTafsirStorage(
    private val directory: suspend () -> String,
    private val files: TafsirFiles,
) {
    private class Slot {
        val lock = Mutex()

        /** Opened on the first read and reused, so scrolling through ayahs does not reopen the file. */
        var database: ReadOnlyDatabase? = null
    }

    // The catalog is fixed, so the map never changes and needs no lock of its own.
    private val slots = DownloadableTafsirs.all.associate { it.slug to Slot() }

    suspend fun directory(): String = directory.invoke()

    /** The absolute path of the database of [slug]. */
    suspend fun pathFor(slug: String): String = "${directory()}/$slug.db"

    /**
     * Runs [block] on the database of [slug].
     *
     * @throws TafsirFileException when the book's file is not on disk, rather than letting SQLite fail to open
     *   it with an error that reads like a passing one.
     */
    suspend fun <T> read(
        slug: String,
        block: (SQLiteConnection) -> T,
    ): T {
        val slot = slotOf(slug)
        return slot.lock.withLock {
            val path = pathFor(slug)
            if (!withContext(Dispatchers.IO) { files.exists(path) }) throw TafsirFileException("$path is missing")
            val database = slot.database ?: ReadOnlyDatabase { path }.also { slot.database = it }
            database.read(block)
        }
    }

    /**
     * Runs [block] with the file of [slug] to itself: no read is in progress, the cached connection is closed,
     * and no read starts until [block] returns. [block] receives the path of the database.
     */
    suspend fun <T> exclusive(
        slug: String,
        block: suspend (path: String) -> T,
    ): T {
        val slot = slotOf(slug)
        return slot.lock.withLock {
            // Forgotten before it is closed: if closing throws, the next read still opens a fresh connection.
            val database = slot.database
            slot.database = null
            database?.close()
            block(pathFor(slug))
        }
    }

    private fun slotOf(slug: String): Slot = requireNotNull(slots[slug]) { "$slug is not in the catalog" }
}
