package com.haithamassoli.aywabayan.data.sqlite

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READONLY
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * One read-only connection to a prebuilt database of the data pack, opened on first use.
 *
 * A single connection is enough: every query of the app is a primary-key lookup or range that takes a few
 * milliseconds at most, and each pack database has its own instance, so the reader's page loads never queue behind a
 * long tafsir read. The one long read, the search's whole text, has a connection of its own
 * ([com.haithamassoli.aywabayan.data.pack.PackDatabases.coreSearch]). An SQLite connection must not be used by
 * two threads at once, hence the [Mutex].
 *
 * @param path resolves the database file; called once, on the first [read]. It may suspend, e.g. until the
 *   data pack is installed.
 */
internal class ReadOnlyDatabase(
    private val path: suspend () -> String,
) {
    private val lock = Mutex()
    private var connection: SQLiteConnection? = null
    private var closed = false

    /** Runs [block] on [Dispatchers.IO] with exclusive use of the connection. */
    suspend fun <T> read(block: (SQLiteConnection) -> T): T =
        withContext(Dispatchers.IO) {
            lock.withLock { block(connectionLocked()) }
        }

    /** Closes the connection. Later [read] calls throw. */
    suspend fun close() {
        lock.withLock {
            closed = true
            connection?.close()
            connection = null
        }
    }

    private suspend fun connectionLocked(): SQLiteConnection {
        check(!closed) { "The database is closed" }
        return connection ?: driver.open(path(), SQLITE_OPEN_READONLY).also { connection = it }
    }

    private companion object {
        // The SQLite compiled into the app: the same version on every platform, independent of the OS.
        val driver = BundledSQLiteDriver()
    }
}
