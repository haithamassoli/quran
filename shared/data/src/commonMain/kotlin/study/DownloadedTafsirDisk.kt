package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.SQLiteException
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.data.sqlite.ReadOnlyDatabase
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * What [DefaultDownloadedTafsirRepository] asks of the disk: whether a book is installed and sound, and the
 * clean-up of what a failed attempt leaves. Kept apart so the repository holds only the state machine.
 */
internal class DownloadedTafsirDisk(
    private val storage: DownloadedTafsirStorage,
    private val source: TafsirSource,
    private val files: TafsirFiles,
) {
    /**
     * Whether [slug] is installed. A temporary file is what an attempt the app did not survive left behind, and
     * a file that is definitely not this book's database is removed, so the book can be installed again. A file
     * that could not be read this time (no free file handle, an I/O error, iOS data protection before the first
     * unlock) is kept and counted as installed: its reads are skipped until they work, and the reader can still
     * delete it.
     */
    suspend fun stateOf(slug: String): TafsirDownloadState =
        storage.exclusive(slug) { path ->
            deleteQuietly("$path.tmp")
            when {
                !files.exists(path) -> {
                    notInstalledState(slug)
                }

                check(path, slug, thorough = false) is Check.Wrong -> {
                    deleteQuietly(path)
                    notInstalledState(slug)
                }

                else -> {
                    TafsirDownloadState.Downloaded
                }
            }
        }

    /** The state of a book that is not on disk: whether a source could install it. */
    suspend fun notInstalledState(slug: String): TafsirDownloadState =
        if (source.has(slug)) TafsirDownloadState.NotDownloaded else TafsirDownloadState.Unavailable

    /** The outcome of checking a database file against the book it should be. */
    sealed interface Check {
        data object Sound : Check

        /** Definitely not a usable database of the book: another book, another schema, or not SQLite at all. */
        data class Wrong(
            val problem: String,
        ) : Check

        /** Could not be read this time; says nothing about the file itself. */
        data class Unreadable(
            val problem: String,
        ) : Check
    }

    /** Checks that [path] is a usable database of [slug]; see [downloadedTafsirProblem] for [thorough]. */
    suspend fun check(
        path: String,
        slug: String,
        thorough: Boolean,
    ): Check {
        val database = ReadOnlyDatabase { path }
        return try {
            database.read { it.downloadedTafsirProblem(slug, thorough) }?.let(Check::Wrong) ?: Check.Sound
        } catch (e: SQLiteException) {
            val message = e.message.orEmpty()
            if (DEFINITE_ERRORS.any { it in message }) Check.Wrong(message) else Check.Unreadable(message)
        } finally {
            withContext(NonCancellable) { database.close() }
        }
    }

    /** Deletes [path] if it can; for leftovers whose removal must not hide the error being reported. */
    fun deleteQuietly(path: String) {
        try {
            files.delete(path)
        } catch (_: TafsirFileException) {
            // Left for the next start-up scan, which removes temporary files again.
        }
    }

    suspend fun temporaryPathOf(slug: String): String = "${storage.pathFor(slug)}.tmp"

    private companion object {
        /**
         * SQLite errors that describe the file rather than the moment: SQLITE_NOTADB, SQLITE_CORRUPT and a missing
         * table or column. Matched on the message, the only detail `SQLiteException` carries on every platform.
         */
        val DEFINITE_ERRORS = listOf("not a database", "malformed", "no such table", "no such column")
    }
}
