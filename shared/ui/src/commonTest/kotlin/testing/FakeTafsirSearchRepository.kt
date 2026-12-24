package com.haithamassoli.aywabayan.ui.testing

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.tafsirsearch.QuranTopics
import com.haithamassoli.aywabayan.core.tafsirsearch.SearchDictionary
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirIndex
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirIndexWriter
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirResults
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirSourceIndex
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirTextSearch
import com.haithamassoli.aywabayan.core.tafsirsearch.tafsirSnippet
import com.haithamassoli.aywabayan.data.tafsirsearch.IndexState
import com.haithamassoli.aywabayan.data.tafsirsearch.SearchableTafsir
import com.haithamassoli.aywabayan.data.tafsirsearch.TafsirMatch
import com.haithamassoli.aywabayan.data.tafsirsearch.TafsirSearchRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** The real search over the made-up [texts] of a few books, all of them ready until a test says otherwise. */
internal class FakeTafsirSearchRepository(
    private val texts: Map<TafsirBook, Map<AyahKey, String>> = emptyMap(),
    dictionary: String = "",
    topics: String = "",
) : TafsirSearchRepository {
    override val books = MutableStateFlow(texts.keys.map { SearchableTafsir(it, IndexState.Ready) })

    /** With this set every search fails, like one whose files cannot be read. */
    var failing = false
    var prepared = false
        private set

    private val topics = QuranTopics(topics)
    private val search = TafsirTextSearch(SearchDictionary(dictionary), this.topics, TafsirIndex(this.topics.index()))
    private val indexes =
        texts.mapValues { (_, entries) ->
            val writer = TafsirIndexWriter()
            entries.forEach { (key, text) -> writer.add(key, text) }
            TafsirIndex(writer.build())
        }

    fun setState(
        slug: String,
        state: IndexState,
    ) = books.update { books -> books.map { if (it.book.slug == slug) it.copy(index = state) else it } }

    override fun prepare() {
        prepared = true
    }

    override suspend fun search(
        text: String,
        within: Set<String>?,
        surah: Int?,
        widened: Boolean,
    ): TafsirResults {
        check(!failing) { "no index (test)" }
        val sources =
            books.value
                .filter { it.index == IndexState.Ready && (within == null || it.book.slug in within) }
                .map { TafsirSourceIndex(it.book.slug, indexes.getValue(it.book)) }
        return search.search(text, sources, surah, widened)
    }

    override suspend fun matches(
        results: TafsirResults,
        range: IntRange,
        within: Set<String>?,
    ): List<TafsirMatch> =
        results.hits.slice(range).mapNotNull { hit ->
            val passage = hit.passages.firstOrNull() ?: return@mapNotNull null
            val book = texts.keys.first { it.slug == passage.source }
            val snippet = tafsirSnippet(texts.getValue(book).getValue(hit.ayah), passage.passage, results.query)
            snippet?.let { TafsirMatch(hit.ayah, book, it, hit.passages.size - 1) }
        }
}
