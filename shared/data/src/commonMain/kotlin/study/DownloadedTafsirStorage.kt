package com.haithamassoli.aywabayan.data.study

import com.haithamassoli.aywabayan.data.sqlite.ReadOnlyDatabase

/**
 * Manages the per-tafsir `.db` files in the app's internal storage. Each downloaded tafsir is a standalone
 * SQLite database at `{directory}/{slug}.db`; opening and querying it is the same `ReadOnlyDatabase` used for
 * the pack databases.
 *
 * Connections are opened lazily and cached by slug so a tafsir viewer that scrolls through ayahs reuses the
 * same connection.
 */
internal class DownloadedTafsirStorage(
    private val directory: suspend () -> String,
) {
    // One connection per slug, opened on first query. The map itself is guarded by @Synchronized.
    private val databases = mutableMapOf<String, ReadOnlyDatabase>()

    /** The absolute path where a tafsir's database should be stored. */
    suspend fun pathFor(slug: String): String = "${directory()}/$slug.db"

    /** A read-only connection to the database of [slug], opened on first use. */
    @Synchronized
    fun database(slug: String): ReadOnlyDatabase = databases.getOrPut(slug) { ReadOnlyDatabase { pathFor(slug) } }

    /**
     * Closes the cached connection for [slug], if one was opened. Called before deleting the file so the
     * connection is not reused on a file that is about to disappear.
     */
    suspend fun evict(slug: String) {
        val db = synchronized(this) { databases.remove(slug) }
        db?.close()
    }
}
