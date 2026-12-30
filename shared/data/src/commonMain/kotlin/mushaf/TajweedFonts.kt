package com.haithamassoli.aywabayan.data.mushaf

import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.data.blockingDispatcher
import com.haithamassoli.aywabayan.data.listening.runCatchingIo
import com.haithamassoli.aywabayan.data.listening.writeAtomically
import com.haithamassoli.aywabayan.data.network.httpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.isSuccess
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.ByteString.Companion.toByteString
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

/**
 * The server gave another font than the one the app pairs with the page: it corrects a font now and then, and until an
 * update of the app has reviewed the new one, the page keeps its ordinary ink.
 */
internal class ChangedFontException(
    page: Int,
) : IllegalStateException("Unexpected QCF font for page $page")

/** How much of the tajweed mushaf the reader keeps: pages downloaded for good, and the bytes they take. */
data class SavedFonts(
    val pages: Int = 0,
    val bytes: Long = 0,
    /**
     * Pages the download had to leave out: the server gave other fonts than this version of the app knows
     * ([ChangedFontException]). An update brings them as a rule; the next download asks for them again all the same.
     */
    val changed: Int = 0,
)

/**
 * QCF 4 reuses the same character codes for different words on each page. Only the exact font paired
 * with our line breaks may reach the renderer, including when reading back an interrupted cache write.
 *
 * A page opened while reading goes to [cacheDirectory], which the system may empty whenever it wants the room. The
 * whole mushaf, downloaded on purpose ([download]), goes to the folder of [downloads], which it never touches. A
 * downloaded file carries the start of its font's digest in its name: when an update of the app pairs a page with a
 * corrected font, the old file no longer counts and the next download replaces it.
 */
class TajweedFonts internal constructor(
    cacheDirectory: String,
    private val downloads: suspend () -> String,
    private val fetch: suspend (Int) -> ByteArray = ::downloadFont,
) {
    private val cache = cacheDirectory.toPath() / "qcf4"
    private val files = FileSystem.SYSTEM

    /** Held for the disk alone, never for a request: a slow download must not keep a page from opening. */
    private val disk = Mutex()

    suspend fun page(
        number: Int,
        sha256: String,
    ): ByteArray =
        withContext(blockingDispatcher) {
            require(Mushaf.isValidPage(number))
            val kept = downloads().toPath() / fileName(number, sha256)
            val cached = cached(number)
            disk.withLock { read(kept, sha256) ?: read(cached, sha256) }
                ?: fetchVerified(number, sha256).also { bytes ->
                    disk.withLock {
                        // A damaged download is mended where it is. Without disk space the verified page can still be
                        // used for this visit.
                        runCatchingIo { files.writeAtomically(if (files.exists(kept)) kept else cached, bytes) }
                    }
                }
        }

    /** What is downloaded of the mushaf whose fonts have these [digests], in the order of its pages. */
    suspend fun saved(digests: List<String>): SavedFonts =
        withContext(blockingDispatcher) {
            kept(digests).run { SavedFonts(sizes.size, sizes.values.sum(), changed.size) }
        }

    /**
     * Keeps every page not downloaded yet, moving those already in the cache, and says after each one how far it is.
     * A failure or a cancel leaves the pages it has, and the next call goes on from them. A page whose font changed
     * on the server is marked and left out rather than stopping the others.
     */
    suspend fun download(
        digests: List<String>,
        progress: suspend (SavedFonts) -> Unit,
    ) = withContext(blockingDispatcher) {
        require(digests.size == Mushaf.PAGE_COUNT)
        val folder = downloads().toPath()
        val kept = kept(digests)
        // The marked pages are asked for again, so they count anew.
        var saved = SavedFonts(kept.sizes.size, kept.sizes.values.sum())
        progress(saved)
        digests.forEachIndexed { index, digest ->
            val number = index + 1
            val name = fileName(number, digest)
            if (name in kept.sizes) return@forEachIndexed
            val bytes =
                try {
                    disk.withLock { read(cached(number), digest) } ?: fetchVerified(number, digest)
                } catch (_: ChangedFontException) {
                    null
                }
            currentCoroutineContext().ensureActive()
            saved =
                disk.withLock {
                    if (bytes == null) {
                        files.writeAtomically(folder / (name + CHANGED), ByteArray(0))
                        saved.copy(changed = saved.changed + 1)
                    } else {
                        files.writeAtomically(folder / name, bytes)
                        runCatchingIo { files.delete(cached(number)) }
                        saved.copy(pages = saved.pages + 1, bytes = saved.bytes + bytes.size)
                    }
                }
            progress(saved)
        }
        // What is left belongs to an older version of the app, or marks a page that came after all.
        val current = kept(digests).run { sizes.keys + changed }
        disk.withLock {
            files.listOrNull(folder).orEmpty().filter { it.name !in current }.forEach { old ->
                runCatchingIo { files.delete(old) }
            }
        }
    }

    /** Deletes the downloaded pages. Those opened from now on come from the network again. */
    suspend fun removeDownload() =
        withContext(blockingDispatcher) {
            val folder = downloads().toPath()
            // The folder itself stays: on iOS it carries the mark that keeps it out of the backups.
            disk.withLock { files.listOrNull(folder).orEmpty().forEach(files::delete) }
        }

    /**
     * The files of the folder that belong to the fonts of [digests]. A font is written whole or not at all, so its
     * name is enough; only an empty file, which a crash of the device can leave, does not count.
     */
    private suspend fun kept(digests: List<String>): Kept {
        val names = digests.mapIndexedTo(mutableSetOf()) { index, digest -> fileName(index + 1, digest) }
        val found = files.listOrNull(downloads().toPath()).orEmpty()
        val sizes =
            found
                .filter { it.name in names }
                .associate { it.name to (runCatchingIo { files.metadata(it).size } ?: 0L) }
                .filterValues { it > 0 }
        val changed =
            found.map { it.name }.filterTo(mutableSetOf()) { name ->
                val font = name.removeSuffix(CHANGED)
                font != name && font in names && font !in sizes
            }
        return Kept(sizes, changed)
    }

    /** The downloaded fonts by file name with their sizes, and the marks of the pages left out. */
    private class Kept(
        val sizes: Map<String, Long>,
        val changed: Set<String>,
    )

    private suspend fun fetchVerified(
        number: Int,
        sha256: String,
    ): ByteArray = fetch(number).also { if (!it.matches(sha256)) throw ChangedFontException(number) }

    private fun read(
        path: Path,
        sha256: String,
    ): ByteArray? = runCatchingIo { files.read(path) { readByteArray() } }?.takeIf { it.matches(sha256) }

    private fun cached(number: Int): Path = cache / "$number.ttf"

    private fun fileName(
        number: Int,
        sha256: String,
    ) = "$number-${sha256.take(DIGEST_LENGTH)}.ttf"

    private companion object {
        const val DIGEST_LENGTH = 12

        /** Ends the name of the empty file that stands for a page left out. */
        const val CHANGED = ".changed"
    }
}

private fun ByteArray.matches(sha256: String) = toByteString().sha256().hex() == sha256

private val fontClient by lazy {
    httpClient {
        install(HttpTimeout) { requestTimeoutMillis = 20_000 }
    }
}

private suspend fun downloadFont(number: Int): ByteArray {
    val response = fontClient.get("https://verses.quran.foundation/fonts/quran/hafs/v4/colrv1/ttf/p$number.ttf")
    check(response.status.isSuccess()) { "QCF download failed: ${response.status.value}" }
    return response.bodyAsBytes()
}
