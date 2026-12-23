package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.SQLiteException
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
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
     * is removed. A file that is definitely not this book's database is [TafsirDownloadState.Damaged]: kept, so
     * nothing the reader installed disappears without a word, and offered for reinstalling. A file that could not
     * be read this time (no free file handle, an I/O error, iOS data protection before the first unlock) counts
     * as installed: its reads report the failure until they work.
     */
    suspend fun stateOf(slug: String): TafsirDownloadState =
        storage.exclusive(slug) { path ->
            deleteQuietly("$path.tmp")
            deleteQuietly("$path.tmp$DUMP_SUFFIX")
            when {
                !files.exists(path) -> {
                    notInstalledState(slug)
                }

                check(path, slug, thorough = false) is Check.Wrong -> {
                    TafsirDownloadState.Damaged
                }

                else -> {
                    TafsirDownloadState.Downloaded
                }
            }
        }

    /** The state of every book in the catalog, from what is in the storage folder. */
    suspend fun scan(): List<Pair<DownloadableTafsir, TafsirDownloadState>> {
        files.createDirectories(storage.directory())
        return DownloadableTafsirs.all.map { tafsir -> tafsir to stateOf(tafsir.slug) }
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
            classify(e)
        } finally {
            withContext(NonCancellable) { database.close() }
        }
    }

    /** The text of [slug] for [key], or why the book's file could not be read. */
    suspend fun readText(
        slug: String,
        key: AyahKey,
    ): Read =
        try {
            Read.Text(storage.read(slug) { it.loadDownloadedTafsirText(key) })
        } catch (e: SQLiteException) {
            Read.Failed(classify(e))
        } catch (e: TafsirFileException) {
            // The file went missing behind the app's back; only installing it again brings it back.
            Read.Failed(Check.Wrong(e.message.orEmpty()))
        }

    sealed interface Read {
        /** The book was read; [text] is `null` when it has no entry for the ayah, which is not a fault. */
        data class Text(
            val text: String?,
        ) : Read

        /** The book could not be read: [check] says whether the file is wrong or only this read failed. */
        data class Failed(
            val check: Check,
        ) : Read
    }

    /** Whether [error], met while reading a book, says the file is wrong or only that this read failed. */
    fun classify(error: SQLiteException): Check {
        val message = error.message.orEmpty()
        return if (DEFINITE_ERRORS.any { it in message }) Check.Wrong(message) else Check.Unreadable(message)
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
