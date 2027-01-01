package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.SQLiteException
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.HostedTafsir
import com.haithamassoli.aywabayan.core.study.quranpedia.TafsirChapter
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.GzipSource
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.buffer
import okio.use

/**
 * Downloads the books we keep a copy of ([HostedTafsir]), each as one compressed file with a surah on every line. The
 * file is stored beside the database first ([DUMP_SUFFIX]), so a dropped connection goes on where it stopped.
 *
 * [others] has every other book, and the development copies of these ones, which it is asked for first.
 */
internal class HostedTafsirSource(
    private val bundled: TafsirSource,
    private val others: TafsirSource,
    private val fetch: suspend (HostedTafsir, Path, (Float) -> Unit) -> Unit = ::fetchHosted,
) : TafsirSource {
    override suspend fun has(slug: String): Boolean = DownloadableTafsirs.find(slug) != null

    override suspend fun copyTo(
        slug: String,
        targetPath: String,
        onProgress: (Float) -> Unit,
    ) {
        val book = DownloadableTafsirs.find(slug) ?: throw sourceUnavailable(slug)
        val source = book.hosted
        if (source == null || bundled.has(slug)) return others.copyTo(slug, targetPath, onProgress)

        val packed = "$targetPath$DUMP_SUFFIX".toPath()
        try {
            fetch(source, packed) { onProgress(it * DOWNLOAD_SHARE) }
            writeTafsir(book, targetPath) { db ->
                var count = 0
                readChapters(packed, { onProgress(DOWNLOAD_SHARE + it * (1 - DOWNLOAD_SHARE)) }) { chapter ->
                    // A count of ayahs alone would pass a book whose texts are missing, or that has a wrong ayah for a
                    // missing one.
                    val isWhole =
                        chapter.verses.all { (ayah, passage) ->
                            AyahKey.isValid(chapter.surah, ayah) && !chapter.passages[passage].isNullOrBlank()
                        }
                    if (!isWhole) invalidTafsir("Wrong ayahs or no text: $slug, surah ${chapter.surah}")
                    db.insertChapter(chapter)
                    count += chapter.verses.size
                }
                // The file never changes, so every ayah it had when it was measured has to be there.
                if (count != book.ayahCount) invalidTafsir("Incomplete book: $slug ($count ayahs)")
            }
        } catch (e: SQLiteException) {
            // A passage that is there twice is a fault of the file as much as a full disk is one of the device.
            throw TafsirFileException("Could not write $slug", e)
        } finally {
            deleteQuietly(packed)
        }
    }

    private suspend fun readChapters(
        packed: Path,
        onProgress: (Float) -> Unit,
        onChapter: (TafsirChapter) -> Unit,
    ) {
        try {
            FileSystem.SYSTEM.openReadOnly(packed).use { file ->
                val size = file.size().coerceAtLeast(1)
                val source = file.source()
                GzipSource(source).buffer().use { lines ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val line = lines.readUtf8Line() ?: break
                        val chapter = json.decodeFromString<HostedChapter>(line)
                        onChapter(TafsirChapter(chapter.surah, chapter.passages, chapter.verses))
                        onProgress(file.position(source).toFloat() / size)
                    }
                }
            }
        } catch (_: IOException) {
            // Not a gzip file, or one that fails its checksum.
            invalidTafsir("Unreadable file")
        } catch (_: SerializationException) {
            // The error can include text of the book, which must not be logged.
            invalidTafsir("Invalid chapter")
        }
    }
}

@Serializable
private data class HostedChapter(
    val surah: Int,
    val passages: Map<Int, String>,
    val verses: Map<Int, Int>,
)

private val json = Json { ignoreUnknownKeys = true }

private suspend fun fetchHosted(
    source: HostedTafsir,
    target: Path,
    onProgress: (Float) -> Unit,
) {
    val isWhole = downloadResuming(source.url, target, onProgress) == Outcome.Whole
    if (!isWhole) {
        throw TafsirOperationException(TafsirOperationException.Reason.Network, "Could not fetch ${source.file}")
    }
}

private const val DOWNLOAD_SHARE = 0.85f
