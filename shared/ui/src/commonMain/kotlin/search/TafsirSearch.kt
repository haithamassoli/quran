package com.haithamassoli.aywabayan.ui.search

import androidx.compose.runtime.Immutable
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.SurahEntry
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirResults
import com.haithamassoli.aywabayan.core.tafsirsearch.suggestedQuery
import com.haithamassoli.aywabayan.data.tafsirsearch.IndexState
import com.haithamassoli.aywabayan.data.tafsirsearch.TafsirMatch
import com.haithamassoli.aywabayan.data.tafsirsearch.TafsirSearchRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update

/** What the reader narrowed the results in the tafsirs to: these [books] (slugs; none chosen is all) and [surah]. */
@Immutable
internal data class TafsirFilters(
    val books: Set<String> = emptySet(),
    val surah: Int? = null,
) {
    val any: Boolean get() = books.isNotEmpty() || surah != null

    /** Without the books that are gone; as it is while [onDevice] is not known. */
    fun keptTo(onDevice: Set<String>): TafsirFilters =
        if (onDevice.isEmpty() || onDevice.containsAll(books)) this else copy(books = books intersect onDevice)
}

/** The books that can be searched, and those that cannot yet. */
@Immutable
internal data class SearchedBooks(
    val all: List<TafsirBook> = emptyList(),
    val preparing: Int = 0,
    val failed: List<TafsirBook> = emptyList(),
)

/** A subject of the Quran and the ayahs that speak of it, with their pages. */
@Immutable
internal data class TopicHit(
    val id: Int,
    val name: String,
    val parent: String?,
    val ayahs: List<SearchHit.Ayah>,
)

/** What the search in the tafsirs shows, beside [SearchUiState]: neither waits for the other. */
internal sealed interface TafsirSearchUiState {
    /** No words to search for: nothing typed, or a number, a reference or a Latin name. */
    data object Idle : TafsirSearchUiState

    /** The first search, which reads the dictionary and the topics; the later ones keep the results they replace. */
    @Immutable
    data class Loading(
        val asked: Asked,
    ) : TafsirSearchUiState

    data object Failed : TafsirSearchUiState

    /** What was searched: [query] as typed, and whether it was [widened] or the reader wanted their own words only. */
    @Immutable
    data class Asked(
        val query: String,
        val filters: TafsirFilters,
        val widened: Boolean,
    )

    /**
     * @property read how many of the hits the [matches] were read from: what the list asks for more after.
     * @property matches the best ones, more of the [total] on demand ([TafsirSearch.showMore]).
     * @property alsoSearched the words of the dictionary the query was widened with.
     * @property suggestion the query with its slip of the pen repaired, which is what was searched.
     */
    @Immutable
    data class Found(
        val asked: Asked,
        val topics: List<TopicHit>,
        val matches: List<TafsirMatch>,
        val read: Int,
        val total: Int,
        val alsoSearched: List<String>,
        val suggestion: String?,
    ) : TafsirSearchUiState
}

/**
 * The search in the text of the tafsirs, a part of [SearchViewModel]: it follows the same [query], and searches again
 * when the filters change or another book becomes ready.
 *
 * @param query the text to search the tafsirs for, or `null` for one that is not Arabic words.
 * @param ayahs the ayahs of the keys given, for the topics: they come with the page each opens.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class TafsirSearch(
    private val repository: TafsirSearchRepository,
    query: Flow<String?>,
    private val ayahs: suspend (List<AyahKey>) -> List<SearchableAyah>,
    surahs: suspend () -> List<SurahEntry>,
    scope: CoroutineScope,
    logger: Logger,
) {
    private val logger = logger.withTag("TafsirSearch")
    private val chosenFilters = MutableStateFlow(TafsirFilters())

    /** What was chosen, without a book deleted since: nothing could undo that choice, or be found with it. */
    private val keptFilters =
        combine(chosenFilters, repository.books) { chosen, books ->
            chosen.keptTo(books.mapTo(mutableSetOf()) { it.book.slug })
        }.distinctUntilChanged()
    val filters: StateFlow<TafsirFilters> =
        keptFilters.stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), TafsirFilters())

    /** The query the reader wants searched in their own words only: another query is widened again. */
    private val unwidened = MutableStateFlow<String?>(null)

    /** How many hits the list has asked for, of the results for [wantedFor]. */
    private val wanted = MutableStateFlow(PAGE)
    private var wantedFor: TafsirSearchUiState.Asked? = null

    val books: StateFlow<SearchedBooks> =
        repository.books
            .map { books ->
                SearchedBooks(
                    all = books.map { it.book },
                    preparing = books.count { it.index is IndexState.Preparing },
                    failed = books.filter { it.index is IndexState.Failed }.map { it.book },
                )
            }.distinctUntilChanged()
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SearchedBooks())

    /** The surahs to choose one from. */
    val surahs: StateFlow<List<SurahEntry>> =
        flow { emit(this@TafsirSearch.logger.loadOrNull("the surahs") { surahs() }.orEmpty()) }
            .stateIn(scope, SharingStarted.Lazily, emptyList())

    private val readyBooks =
        repository.books
            .map { books -> books.filter { it.index == IndexState.Ready }.map { it.book.slug } }
            .distinctUntilChanged()

    private data class Request(
        /** `null` without a query to search the tafsirs for. */
        val asked: TafsirSearchUiState.Asked?,
        /** The books that are ready: a change searches again. */
        val ready: List<String>,
    )

    val state: StateFlow<TafsirSearchUiState> =
        combine(query, keptFilters, unwidened, readyBooks) { text, filters, unwidened, ready ->
            Request(text?.let { TafsirSearchUiState.Asked(it, filters, widened = it != unwidened) }, ready)
        }.distinctUntilChanged()
            .transformLatest { find(it) }
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), TafsirSearchUiState.Idle)

    /** Called whenever the search opens: the books are made ready while the reader types. */
    fun prepare() = repository.prepare()

    fun onFilters(chosen: TafsirFilters) {
        chosenFilters.value = chosen
    }

    /** Searches the words of the dictionary for [query] too, or not. */
    fun onWiden(
        query: String,
        widened: Boolean,
    ) {
        unwidened.value = query.takeUnless { widened }
    }

    /** The end of the list is near, after [read] hits: [TafsirSearchUiState.Found.matches] grows. */
    fun showMore(read: Int) {
        wanted.update { maxOf(it, read + PAGE) }
    }

    private suspend fun FlowCollector<TafsirSearchUiState>.find(request: Request) {
        val asked = request.asked
        if (asked == null) {
            emit(TafsirSearchUiState.Idle)
            return
        }
        // The last results stay until the new ones are here, a few milliseconds later.
        if (state.value == TafsirSearchUiState.Idle) emit(TafsirSearchUiState.Loading(asked))
        // The same question again, as when the reader is back from a tafsir or another book is ready: the list keeps the
        // length it had, and the reader their place in it.
        if (asked != wantedFor) wanted.value = PAGE
        wantedFor = asked
        val within = asked.filters.books.takeIf { it.isNotEmpty() }
        val results =
            logger.loadOrNull("the results in the tafsirs") {
                repository.search(asked.query, within, asked.filters.surah, asked.widened)
            }
        if (results == null) emit(TafsirSearchUiState.Failed) else show(asked, within, results)
    }

    /** Emits [results] a page of matches at a time, each when the list asks for it ([wanted]). */
    private suspend fun FlowCollector<TafsirSearchUiState>.show(
        asked: TafsirSearchUiState.Asked,
        within: Set<String>?,
        results: TafsirResults,
    ) {
        val topics = topicsOf(results)
        val matches = mutableListOf<TafsirMatch>()
        var read = 0
        do {
            val target = wanted.first { it > read }.coerceAtMost(results.hits.size)
            matches +=
                logger
                    .loadOrNull("the matches") { repository.matches(results, read..<target, within) }
                    .orEmpty()
            read = target
            emit(
                TafsirSearchUiState.Found(
                    asked = asked,
                    topics = topics,
                    matches = matches.toList(),
                    read = read,
                    // Hits without a text to show are not promised.
                    total = matches.size + results.hits.size - read,
                    alsoSearched =
                        results.query.expansions
                            .flatMap { it.said }
                            .distinct(),
                    suggestion = suggestedQuery(asked.query, results.query, matches.map { it.snippet }),
                ),
            )
        } while (read < results.hits.size)
    }

    private suspend fun topicsOf(results: TafsirResults): List<TopicHit> {
        val found = ayahs(results.topics.flatMap { it.ayahs }.distinct()).associateBy { it.key }
        return results.topics.mapNotNull { topic ->
            val hits = topic.ayahs.mapNotNull { key -> found[key]?.let(SearchHit::Ayah) }
            if (hits.isEmpty()) null else TopicHit(topic.id, topic.name, topic.parent, hits)
        }
    }

    private companion object {
        const val PAGE = 20
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
