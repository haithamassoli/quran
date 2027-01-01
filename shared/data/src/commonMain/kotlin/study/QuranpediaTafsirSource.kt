package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteException
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.quranpedia.InvalidDumpException
import com.haithamassoli.aywabayan.core.study.quranpedia.QuranpediaBook
import com.haithamassoli.aywabayan.core.study.quranpedia.QuranpediaImport
import com.haithamassoli.aywabayan.core.study.quranpedia.TafsirChapter
import com.haithamassoli.aywabayan.data.sqlite.ReadOnlyDatabase
import com.haithamassoli.aywabayan.data.sqlite.dbKey
import com.haithamassoli.aywabayan.data.sqlite.query
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okio.FileSystem
import okio.GzipSource
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.buffer
import okio.use

/**
 * Downloads the books الموسوعة القرآنية publishes, each as one compressed file, and turns the file into a
 * database here. The file is stored beside the database first ([DUMP_SUFFIX]) and unpacked as it is read, never whole.
 *
 * [others] has every other book, those of the same source that we keep a copy of (`DownloadableTafsir.hosted`), and the
 * development copies of these ones, which it is asked for first.
 */
internal class QuranpediaTafsirSource(
    private val bundled: TafsirSource,
    private val others: TafsirSource,
    private val core: ReadOnlyDatabase,
    private val fetch: suspend (QuranpediaBook, Path, (Float) -> Unit) -> Unit = ::fetchDump,
) : TafsirSource {
    override suspend fun has(slug: String): Boolean = DownloadableTafsirs.find(slug) != null

    override suspend fun copyTo(
        slug: String,
        targetPath: String,
        onProgress: (Float) -> Unit,
    ) {
        val book = DownloadableTafsirs.find(slug) ?: throw sourceUnavailable(slug)
        val source = book.quranpedia.takeIf { book.hosted == null }
        if (source == null || bundled.has(slug)) return others.copyTo(slug, targetPath, onProgress)

        val dump = "$targetPath$DUMP_SUFFIX".toPath()
        try {
            fetch(source, dump) { onProgress(it * DOWNLOAD_SHARE) }
            val chapters = convert(source, dump) { onProgress(DOWNLOAD_SHARE + it * (1 - DOWNLOAD_SHARE)) }
            // The source corrects its books, so a few ayahs may move; a book cut short loses far more.
            val count = chapters.sumOf { it.verses.size }
            if (count < book.ayahCount * COMPLETE) invalidTafsir("Incomplete book: $slug ($count ayahs)")
            writeTafsir(book, targetPath) { db ->
                for (chapter in chapters) db.insertChapter(chapter)
            }
        } catch (e: InvalidDumpException) {
            invalidTafsir("$slug: ${e.message}")
        } catch (e: SQLiteException) {
            throw TafsirFileException("Could not write $slug", e)
        } finally {
            deleteQuietly(dump)
        }
    }

    private suspend fun convert(
        source: QuranpediaBook,
        dump: Path,
        onProgress: (Float) -> Unit,
    ): List<TafsirChapter> {
        val ayahs = ayahTexts()
        val import = QuranpediaImport(source, ayahs::get)
        try {
            import.feedFrom(dump, onProgress)
        } catch (_: IOException) {
            // Not a gzip file, or one that fails its checksum.
            invalidTafsir("Unreadable dump ${source.id}")
        }
        return import.chapters()
    }

    private suspend fun QuranpediaImport.feedFrom(
        dump: Path,
        onProgress: (Float) -> Unit,
    ) = FileSystem.SYSTEM.openReadOnly(dump).use { file ->
        val size = file.size().coerceAtLeast(1)
        val packed = file.source()
        val buffer = ByteArray(BUFFER)
        GzipSource(packed).buffer().use { unpacked ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = unpacked.read(buffer)
                if (count < 0) break
                feed(buffer, count)
                onProgress(file.position(packed).toFloat() / size)
            }
        }
    }

    /** The words of every ayah, which show where an ayah's commentary starts in a book without headings. */
    private suspend fun ayahTexts(): Map<AyahKey, String> =
        core
            .read { db ->
                db.query("SELECT surah, ayah, text_plain FROM ayah") { AyahKey(getInt(0), getInt(1)) to getText(2) }
            }.toMap()
}

internal fun SQLiteConnection.insertChapter(chapter: TafsirChapter) {
    prepare("INSERT INTO passage VALUES (?, ?)").use { insert ->
        for ((ayah, text) in chapter.passages) {
            insert.bindInt(1, AyahKey(chapter.surah, ayah).dbKey)
            insert.bindText(2, text)
            insert.step()
            insert.reset()
        }
    }
    insertVerses(chapter.surah, chapter.verses)
}

private suspend fun fetchDump(
    source: QuranpediaBook,
    target: Path,
    onProgress: (Float) -> Unit,
) {
    val isWhole = downloadResuming(source.url, target, onProgress) == Outcome.Whole
    if (!isWhole) {
        throw TafsirOperationException(TafsirOperationException.Reason.Network, "Could not fetch dump ${source.id}")
    }
}

internal fun deleteQuietly(path: Path) {
    try {
        FileSystem.SYSTEM.delete(path)
    } catch (_: IOException) {
        // The start-up scan removes it.
    }
}

/** What the downloaded file is called, next to the temporary database it becomes. */
internal const val DUMP_SUFFIX = ".gz"

private const val BUFFER = 64 * 1024
private const val COMPLETE = 0.95
private const val DOWNLOAD_SHARE = 0.85f
