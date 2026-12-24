package com.haithamassoli.aywabayan.data.tafsirsearch

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteException
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.data.sqlite.ReadOnlyDatabase
import com.haithamassoli.aywabayan.data.sqlite.ayahKeyOf
import com.haithamassoli.aywabayan.data.sqlite.ayahKeys
import com.haithamassoli.aywabayan.data.sqlite.query
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirStorage
import com.haithamassoli.aywabayan.data.study.TafsirFileException
import com.haithamassoli.aywabayan.data.study.loadDownloadedTafsirText
import com.haithamassoli.aywabayan.data.study.loadTafsirTexts
import okio.FileSystem
import okio.Path.Companion.toPath

/** The text of the books, the bundled ones (positive ids) and the downloaded ones, for the search. */
internal class TafsirTexts(
    private val study: ReadOnlyDatabase,
    private val studyPath: suspend () -> String,
    private val storage: DownloadedTafsirStorage,
    private val files: FileSystem = FileSystem.SYSTEM,
) {
    /** Tells one text of [book] from another: its file's size and time, which a reinstall and an app update change. */
    suspend fun version(book: TafsirBook): String {
        val path = if (book.isBundled) studyPath() else storage.pathFor(book.slug)
        val file = files.metadata(path.toPath())
        return "${file.size}-${file.lastModifiedAtMillis}"
    }

    /**
     * The entries of [ayahs] of [surah] in mushaf order. A few at a time, so that the tafsir screen and a deletion of the
     * book get their turn at the file while it is indexed; and البقرة alone is tens of megabytes in the largest books.
     */
    suspend fun entries(
        book: TafsirBook,
        surah: Int,
        ayahs: IntRange,
    ): List<Pair<AyahKey, String>> {
        val keys = ayahKeys(surah, ayahs)
        val where = "ayah_key BETWEEN ${keys.first} AND ${keys.last}"
        return if (book.isBundled) {
            study.read { it.entries("SELECT ayah_key, text FROM tafsir WHERE $where AND book = ${book.id}") }
        } else {
            storage.read(book.slug) { it.entries("SELECT ayah_key, text FROM tafsir WHERE $where") }
        }
    }

    /** What [book] says of [key]; `null` when it says nothing or can no longer be read. */
    suspend fun entry(
        book: TafsirBook,
        key: AyahKey,
    ): String? =
        try {
            if (book.isBundled) {
                study.read { it.loadTafsirTexts(key, setOf(book.id)) }.firstOrNull()?.second
            } else {
                storage.read(book.slug) { it.loadDownloadedTafsirText(key) }
            }
        } catch (_: TafsirFileException) {
            // Deleted since it was searched: the result goes with it.
            null
        } catch (_: SQLiteException) {
            // The tafsir screen names a book that cannot be read and offers what to do about it.
            null
        }

    private fun SQLiteConnection.entries(sql: String): List<Pair<AyahKey, String>> =
        query("$sql ORDER BY ayah_key") { ayahKeyOf(getInt(0)) to getText(1) }

    private val TafsirBook.isBundled: Boolean get() = id > 0
}
