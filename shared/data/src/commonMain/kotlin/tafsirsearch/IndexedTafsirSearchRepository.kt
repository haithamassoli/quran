package com.haithamassoli.aywabayan.data.tafsirsearch

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.tafsirsearch.QuranTopics
import com.haithamassoli.aywabayan.core.tafsirsearch.SearchDictionary
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirIndex
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirQuery
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirResults
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirSourceIndex
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirTextSearch
import com.haithamassoli.aywabayan.core.tafsirsearch.tafsirSnippet
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * [TafsirSearchRepository] over the indexes of the books ([TafsirIndexer]) and their [texts].
 *
 * @param compute where the search runs: never the main thread.
 */
internal class IndexedTafsirSearchRepository(
    private val texts: TafsirTexts,
    private val files: TafsirIndexFiles,
    private val searchTexts: TafsirSearchTexts,
    bundledBooks: suspend () -> List<TafsirBook>,
    downloads: DownloadedTafsirRepository,
    private val scope: CoroutineScope,
    private val compute: CoroutineDispatcher = Dispatchers.Default,
) : TafsirSearchRepository {
    private val indexer = TafsirIndexer(texts, files, bundledBooks, downloads, scope, compute)
    override val books: StateFlow<List<SearchableTafsir>> = indexer.books

    /** Replaced when it fails, so that the next search tries again. Touched inside [TafsirIndexer.read] only. */
    private var engine = scope.engine()

    /** The indexes built anew once already: what fails after that is not the file. */
    private val rebuilt = mutableSetOf<String>()

    override fun prepare() = indexer.start()

    override suspend fun search(
        text: String,
        within: Set<String>?,
        surah: Int?,
        widened: Boolean,
    ): TafsirResults =
        indexer.read { ready ->
            val search = engine()
            try {
                withContext(compute) {
                    search.search(text, ready.filter { within == null || it.id in within }, surah, widened)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (
                // An index damaged past its header, as by a power cut, fails wherever the bytes lead.
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                withContext(compute) { search.discardDamaged(text, ready) }
                throw e
            }
        }

    /** Drops the indexes that fail [text] on their own. They are built again, and the search follows them. */
    private suspend fun TafsirTextSearch.discardDamaged(
        text: String,
        ready: List<TafsirSourceIndex>,
    ) {
        if (fails(text, emptyList())) {
            if (rebuilt.add(TAFSIR_TOPICS)) {
                withoutFileErrors { files.delete(TAFSIR_TOPICS) }
                engine = scope.engine()
            }
            return
        }
        ready.filter { fails(text, listOf(it)) && rebuilt.add(it.id) }.forEach { indexer.discard(it.id) }
    }

    private fun TafsirTextSearch.fails(
        text: String,
        sources: List<TafsirSourceIndex>,
    ): Boolean =
        try {
            search(text, sources)
            false
        } catch (
            // The same as above.
            @Suppress("TooGenericExceptionCaught", "SwallowedException") _: Exception,
        ) {
            true
        }

    override suspend fun matches(
        results: TafsirResults,
        range: IntRange,
        within: Set<String>?,
    ): List<TafsirMatch> =
        withContext(compute) {
            val shelf = books.value.map { it.book }.filter { within == null || it.slug in within }
            results.hits.slice(range.first..minOf(range.last, results.hits.lastIndex)).mapNotNull { hit ->
                currentCoroutineContext().ensureActive()
                val found = hit.passages.mapNotNull { passage -> shelf.find { it.slug == passage.source }?.to(passage) }
                found.firstNotNullOfOrNull { (book, passage) ->
                    match(book, hit.ayah, passage.passage, results.query, others = found.size - 1)
                } ?: shelf.firstNotNullOfOrNull { match(it, hit.ayah, passage = 0, results.query, others = 0) }
            }
        }

    private suspend fun match(
        book: TafsirBook,
        ayah: AyahKey,
        passage: Int,
        query: TafsirQuery,
        others: Int,
    ): TafsirMatch? {
        val snippet = texts.entry(book, ayah)?.let { tafsirSnippet(it, passage, query) }
        return snippet?.let { TafsirMatch(ayah, book, it, others) }
    }

    private suspend fun engine(): TafsirTextSearch =
        try {
            engine.await()
        } catch (e: CancellationException) {
            throw e
        } catch (
            // Reading a resource and the disk fails in ways common code cannot name; the caller reports it.
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            engine = scope.engine()
            throw e
        }

    /** Apart from the callers' scopes: a search cancelled by the next letter must not throw away the topics' index. */
    private fun CoroutineScope.engine() =
        async(compute, CoroutineStart.LAZY) {
            val topicsText = searchTexts.topics()
            val topics = QuranTopics(topicsText)
            val version = "${topicsText.length}-${topicsText.hashCode()}"
            val index =
                files.open(TAFSIR_TOPICS, version)?.index
                    ?: topics.index().let {
                        // Without room for the file it is built again next time.
                        withoutFileErrors { files.write(TAFSIR_TOPICS, version) { write(it) } }
                        TafsirIndex(it)
                    }
            TafsirTextSearch(SearchDictionary(searchTexts.dictionary()), topics, index)
        }
}
