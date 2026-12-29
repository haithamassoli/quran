package com.haithamassoli.aywabayan.ui.search

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.JuzEntry
import com.haithamassoli.aywabayan.core.mushaf.QuarterEntry
import com.haithamassoli.aywabayan.core.mushaf.SurahEntry
import com.haithamassoli.aywabayan.core.search.PlaceQuery
import com.haithamassoli.aywabayan.core.search.QuranSearch
import com.haithamassoli.aywabayan.core.search.QuranSearchResult
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.search.placeOf
import com.haithamassoli.aywabayan.core.text.ArabicNormalizer
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.data.search.SearchRepository
import com.haithamassoli.aywabayan.data.tafsirsearch.TafsirSearchRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.withContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** What the search shows under its field. */
internal sealed interface SearchUiState {
    /** Nothing typed yet. */
    data object Idle : SearchUiState

    /** The text of the mushaf is still being read, the first time a query is typed. */
    data object Loading : SearchUiState

    /** The text could not be read (the data pack is broken). */
    data object Failed : SearchUiState

    /**
     * The groups that found something, in display order; empty when nothing matched.
     *
     * @param place what the query names in full, found alone: there are no groups with it.
     */
    data class Results(
        val sections: List<SearchSection>,
        val place: SearchHit? = null,
    ) : SearchUiState {
        val isEmpty: Boolean get() = sections.isEmpty() && place == null
    }
}

/**
 * The groups of the results, in the order the Ayah app shows them, then what the tafsirs say ([TafsirSearch]), which is
 * no [SearchSection]: it has a state of its own.
 */
internal enum class SearchSectionKind { PAGES, SURAHS, JUZ, AYAHS, QUARTERS, TOPICS, TAFSIRS }

@Immutable
internal data class SearchSection(
    val kind: SearchSectionKind,
    val hits: List<SearchHit>,
)

/** One result row. Each opens [page]; an ayah hit also names the ayah to point out there. */
@Immutable
internal sealed interface SearchHit {
    val page: Int

    /** Unique among the hits of one result list, for the lazy list. */
    val key: String

    data class Page(
        override val page: Int,
        val surahNames: List<String>,
    ) : SearchHit {
        override val key: String get() = "page-$page"
    }

    data class Surah(
        val surah: SurahEntry,
    ) : SearchHit {
        override val page: Int get() = surah.startPage
        override val key: String get() = "surah-${surah.number}"
    }

    /** @param text the ayah the juz opens with, when the search has it. */
    data class Juz(
        val juz: JuzEntry,
        val text: String?,
    ) : SearchHit {
        override val page: Int get() = juz.startPage
        override val key: String get() = "juz-${juz.number}"
    }

    data class Ayah(
        val ayah: SearchableAyah,
    ) : SearchHit {
        override val page: Int get() = ayah.page
        override val key: String get() = "ayah-${ayah.key}"
    }

    data class Quarter(
        val quarter: QuarterEntry,
    ) : SearchHit {
        override val page: Int get() = quarter.startPage
        override val key: String get() = "quarter-${quarter.number}"
    }
}

/**
 * The reader's search ([QuranSearch]): pages, surahs, ajza', ayahs and quarters found by one field.
 *
 * Only an Arabic text query needs the whole mushaf. Start that read during the typing pause and keep it
 * for the lifetime of the reader. A page number, a place named in full or a Latin name needs at most one ayah.
 * Each query waits for typing to pause ([TYPING_DEBOUNCE]) and runs on [searchDispatcher].
 *
 * The same words are looked for in the tafsirs ([tafsirs]), with a state of their own.
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
internal class SearchViewModel(
    private val search: SearchRepository,
    private val mushaf: MushafRepository,
    tafsirSearch: TafsirSearchRepository,
    logger: Logger,
    private val searchDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val logger = logger.withTag("Search")
    private val mutableQuery = MutableStateFlow("")

    /** The text in the field, as typed. */
    val query: StateFlow<String> = mutableQuery.asStateFlow()

    // Replaced by a fresh one when a read fails, so that the next query tries again (after a pack reinstall, say).
    // Only touched on the main thread, by viewModelScope.
    private var index: Deferred<SearchIndex?> = fullIndex()

    private val settledQuery =
        mutableQuery
            .map { it.trim() }
            .distinctUntilChanged()
            .debounce { if (it.isEmpty()) Duration.ZERO else TYPING_DEBOUNCE }

    val state: StateFlow<SearchUiState> =
        settledQuery
            .transformLatest { query ->
                if (query.isEmpty()) {
                    emit(SearchUiState.Idle)
                    return@transformLatest
                }
                val place = placeOf(query)
                if (place != null) {
                    emit(hitOf(place)?.let { SearchUiState.Results(emptyList(), it) } ?: SearchUiState.Failed)
                    return@transformLatest
                }
                val fullText = needsFullText(query)
                if (fullText && !index.isCompleted) emit(SearchUiState.Loading)
                val ready = if (fullText) awaitIndex() else navigationIndex(query)
                if (ready == null) {
                    emit(SearchUiState.Failed)
                } else {
                    emit(SearchUiState.Results(withContext(searchDispatcher) { ready.sections(query) }))
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SearchUiState.Idle)

    val tafsirs =
        TafsirSearch(
            repository = tafsirSearch,
            query = settledQuery.map { query -> query.takeIf(::needsFullText) },
            ayahs = { keys -> if (keys.isEmpty()) emptyList() else awaitIndex()?.ayahs(keys).orEmpty() },
            surahs = mushaf::surahs,
            scope = viewModelScope,
            logger = logger,
        )

    fun onQueryChange(text: String) {
        if (needsFullText(text)) index.start()
        mutableQuery.value = text
    }

    /**
     * What the keyboard's search key opens: the page of a number alone, or the place the query names. Read from the
     * query itself, as the results may still be on their way. Nothing once the query was changed meanwhile.
     */
    suspend fun submitted(): SearchHit? {
        val query = mutableQuery.value
        return QuranSearch.pageNumberOf(query)?.let { SearchHit.Page(it, surahNames = emptyList()) }
            ?: placeOf(query)?.let { hitOf(it) }?.takeIf { mutableQuery.value == query }
    }

    // Arabic-Indic digits also lie in the Arabic block, including while typing an incomplete reference.
    private fun needsFullText(query: String): Boolean =
        query.any { ArabicNormalizer.isArabic(it) && !it.isDigit() } && placeOf(query) == null

    /** [place] with what its row says of it; `null` when it could not be read. */
    private suspend fun hitOf(place: PlaceQuery): SearchHit? =
        logger.loadOrNull("the place searched for") {
            when (place) {
                is PlaceQuery.Ayah -> {
                    search.searchableAyah(place.key)?.let(SearchHit::Ayah)
                }

                is PlaceQuery.Page -> {
                    mushaf.surahs().pageHit(place.number)
                }

                is PlaceQuery.Juz -> {
                    mushaf.juzs().find { it.number == place.number }?.let {
                        SearchHit.Juz(it, search.searchableAyah(it.start)?.text)
                    }
                }

                // Its quarters are in the order of the mushaf: the first is where it starts.
                is PlaceQuery.Hizb -> {
                    mushaf.quarters().find { it.hizb == place.number }?.let(SearchHit::Quarter)
                }
            }
        }

    private fun fullIndex(): Deferred<SearchIndex?> =
        viewModelScope.async(start = CoroutineStart.LAZY) { readIndex { search.searchableAyahs() } }

    private suspend fun navigationIndex(query: String): SearchIndex? {
        // Reuse a successful text search, but never make a page jump wait for one still being built.
        if (index.isCompleted) awaitIndex()?.let { return it }
        return readIndex { juzs ->
            val number = QuranSearch.pageNumberOf(query)
            val key = juzs.firstOrNull { it.number == number }?.start
            listOfNotNull(key?.let { search.searchableAyah(it) })
        }
    }

    private suspend fun readIndex(ayahsFor: suspend (List<JuzEntry>) -> List<SearchableAyah>): SearchIndex? =
        logger.loadOrNull("the text of the mushaf") {
            val juzs = mushaf.juzs()
            val ayahs = ayahsFor(juzs)
            val surahs = mushaf.surahs()
            val quarters = mushaf.quarters()
            withContext(searchDispatcher) { SearchIndex(QuranSearch(ayahs), surahs, juzs, quarters) }
        }

    private suspend fun awaitIndex(): SearchIndex? {
        val current = index
        return current.await().also { if (it == null && index === current) index = fullIndex() }
    }

    private companion object {
        val TYPING_DEBOUNCE = 150.milliseconds
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

private fun List<SurahEntry>.pageHit(page: Int): SearchHit.Page =
    SearchHit.Page(page, filter { page in it.startPage..it.endPage }.map { it.nameArabic })

/** The search with what it needs to describe its hits: the index tables. */
private class SearchIndex(
    private val search: QuranSearch,
    private val surahs: List<SurahEntry>,
    private val juzs: List<JuzEntry>,
    private val quarters: List<QuarterEntry>,
) {
    private val surahByNumber = surahs.associateBy { it.number }

    fun ayahs(keys: List<AyahKey>): List<SearchableAyah> = keys.mapNotNull(search::ayah)

    fun sections(query: String): List<SearchSection> = search.search(query).toSections()

    private fun QuranSearchResult.toSections(): List<SearchSection> =
        listOfNotNull(
            section(SearchSectionKind.PAGES, listOfNotNull(page?.let(this@SearchIndex.surahs::pageHit))),
            section(SearchSectionKind.SURAHS, surahs.mapNotNull { surahByNumber[it.number] }.map(SearchHit::Surah)),
            section(SearchSectionKind.JUZ, listOfNotNull(juz?.let(::juzHit))),
            section(SearchSectionKind.AYAHS, ayahs.map(SearchHit::Ayah)),
            section(SearchSectionKind.QUARTERS, hizb?.let(::quarterHits).orEmpty()),
        )

    private fun juzHit(number: Int): SearchHit.Juz? =
        juzs.firstOrNull { it.number == number }?.let { SearchHit.Juz(it, search.ayah(it.start)?.text) }

    private fun quarterHits(hizb: Int): List<SearchHit.Quarter> =
        quarters.filter { it.hizb == hizb }.map(SearchHit::Quarter)

    private fun section(
        kind: SearchSectionKind,
        hits: List<SearchHit>,
    ): SearchSection? = if (hits.isEmpty()) null else SearchSection(kind, hits)
}
