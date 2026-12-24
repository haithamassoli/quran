package com.haithamassoli.aywabayan.data.tafsirsearch

import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.core.study.TafsirShelves
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirIndexWriter
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirSourceIndex
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import com.haithamassoli.aywabayan.data.study.toTafsirBook
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.cancellation.CancellationException

/**
 * The indexes of the books on the device, built in [scope] and kept in step with the books.
 *
 * One coroutine follows the books ([DownloadedTafsirRepository.onDevice]) and drops the index of a book that goes; another
 * indexes the books without one, one after the other, so that a search can use the first while the largest is still being
 * read. Neither touches the installation of a book: a book can be read before it can be searched.
 *
 * A search holds [lock] ([read]), and so does closing an index: a book deleted under a search goes when the search is
 * done.
 *
 * @param compute where the texts are read and indexed: never the main thread.
 */
internal class TafsirIndexer(
    private val texts: TafsirTexts,
    private val files: TafsirIndexFiles,
    private val bundledBooks: suspend () -> List<TafsirBook>,
    private val downloads: DownloadedTafsirRepository,
    private val scope: CoroutineScope,
    private val compute: CoroutineDispatcher,
) {
    private val mutableBooks = MutableStateFlow<List<SearchableTafsir>>(emptyList())

    /** The books on the device in the order they are shown, and how far the index of each one is. */
    val books: StateFlow<List<SearchableTafsir>> = mutableBooks.asStateFlow()

    private val lock = Mutex()

    /** The indexes of the ready books, by slug. Guarded by [lock]. */
    private val open = mutableMapOf<String, TafsirIndexFiles.OpenIndex>()

    private var indexing: Job? = null

    /** Starts the work, or starts it again when there was no data pack the last time. */
    fun start() {
        if (indexing?.isActive != true) indexing = scope.launch(compute) { keepIndexed() }
    }

    /** Runs [block] on the indexes of the ready books, in the order of [books]; none of them goes meanwhile. */
    suspend fun <T> read(block: suspend (List<TafsirSourceIndex>) -> T): T =
        lock.withLock {
            block(
                books.value.mapNotNull { (book, _) ->
                    open[book.slug]?.let { TafsirSourceIndex(book.slug, it.index) }
                },
            )
        }

    /** Deletes the index of the ready book [slug], for it to be built again. Called inside [read]. */
    suspend fun discard(slug: String) {
        open.remove(slug)?.close()
        withoutFileErrors { files.delete(slug) }
        mutableBooks.update { books -> books.map { if (it.book.slug == slug) it.copy(index = WAITING) else it } }
    }

    private suspend fun keepIndexed() {
        val bundled =
            try {
                bundledBooks()
            } catch (e: CancellationException) {
                throw e
            } catch (
                // No data pack, which the app says on every screen; the next prepare() asks again.
                @Suppress("TooGenericExceptionCaught") _: Exception,
            ) {
                return
            }
        coroutineScope {
            launch {
                downloads.onDevice.collect { onDevice ->
                    val downloaded =
                        DownloadableTafsirs.all.filter { onDevice[it.slug] == TafsirDownloadState.Downloaded }
                    setBooks(TafsirShelves.sorted(bundled + downloaded.map { it.toTafsirBook() }) { it.slug })
                }
            }
            while (true) {
                val next =
                    mutableBooks
                        .mapNotNull { books ->
                            books.filter { it.index == WAITING }.map { it.book }.minByOrNull(::turn)
                        }.first()
                index(next)
            }
        }
    }

    /**
     * The books of the pack come first, المختصر before all, then the downloaded ones from the smallest: a reader who
     * searches while they are indexed has something to search in at once.
     */
    private fun turn(book: TafsirBook): Long =
        if (book.id > 0) book.id.toLong() else DownloadableTafsirs.find(book.slug)?.sizeBytes ?: Long.MAX_VALUE

    private suspend fun setBooks(wanted: List<TafsirBook>) {
        val slugs = wanted.mapTo(mutableSetOf()) { it.slug }
        // Before the indexes are dropped: a book indexed at this moment then finds itself gone ([setState]).
        mutableBooks.update { before ->
            val states = before.associate { it.book.slug to it.index }
            wanted.map { SearchableTafsir(it, states[it.slug] ?: WAITING) }
        }
        lock.withLock {
            open.keys.filter { it !in slugs }.forEach { open.remove(it)?.close() }
            withoutFileErrors { files.keepOnly(slugs + TAFSIR_TOPICS) }
        }
    }

    private suspend fun index(book: TafsirBook) {
        val state =
            try {
                val version = texts.version(book)
                val index = files.open(book.slug, version) ?: build(book, version)
                lock.withLock { index?.let { open[book.slug] = it } }
                if (index == null) IndexState.Failed("The index was not kept") else IndexState.Ready
            } catch (e: CancellationException) {
                throw e
            } catch (
                // A full disk, a book deleted or damaged while it is read: each platform reports them in its own
                // way, and none may end the indexing of the other books.
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                IndexState.Failed(e.toString())
            }
        setState(book, state)
    }

    private suspend fun build(
        book: TafsirBook,
        version: String,
    ): TafsirIndexFiles.OpenIndex? {
        val writer = TafsirIndexWriter()
        for (surah in 1..TOTAL_SURAHS) {
            currentCoroutineContext().ensureActive()
            for (first in 1..requireNotNull(Surahs.ayahCount(surah)) step AYAHS_AT_ONCE) {
                texts
                    .entries(book, surah, first..<first + AYAHS_AT_ONCE)
                    .forEach { (key, text) -> writer.add(key, text) }
            }
            setState(book, IndexState.Preparing(surah / (TOTAL_SURAHS + 1f)))
        }
        files.write(book.slug, version) { writer.writeTo { bytes, count -> write(bytes, 0, count) } }
        return files.open(book.slug, version)
    }

    /** Leaves out a book deleted meanwhile, whose index [setBooks] has dropped. */
    private suspend fun setState(
        book: TafsirBook,
        state: IndexState,
    ) {
        mutableBooks.update { books ->
            books.map { if (it.book.slug == book.slug) it.copy(index = state) else it }
        }
        if (state == IndexState.Ready && mutableBooks.value.none { it.book.slug == book.slug }) {
            lock.withLock {
                open.remove(book.slug)?.close()
                withoutFileErrors { files.delete(book.slug) }
            }
        }
    }

    private companion object {
        val WAITING = IndexState.Preparing(0f)
        const val AYAHS_AT_ONCE = 10
    }
}
