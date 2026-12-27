package com.haithamassoli.aywabayan.ui.index

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkRepository
import com.haithamassoli.aywabayan.data.history.ReadingHistoryRepository
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.ui.bookmarks.BookmarkSlot
import com.haithamassoli.aywabayan.ui.bookmarks.bookmarkSlots
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.traceSection
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.runningReduce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the index drawer shows. */
internal sealed interface IndexUiState {
    data object Loading : IndexUiState

    /** The index tables could not be read (the data pack is broken). */
    data object Failed : IndexUiState

    data class Ready(
        val surahs: IndexList,
        val quarters: IndexList,
        /** Every bookmark (الفواصل) and the ayah it marks; `null` while they load. */
        val bookmarks: List<BookmarkSlot>?,
        /**
         * The last [RECENT_READINGS] places read (آخر القراءات), most recent first, without the current page;
         * `null` while they load.
         */
        val recent: List<RecentReading>?,
    ) : IndexUiState
}

/** The page the host reported and the ayahs printed on it; [span] is `null` when the page cannot be read. */
private class ShownPage(
    val number: Int,
    val span: PageSpan?,
)

/** Both index lists as marked for [page], `null` until the host reports a page. */
private class PageLists(
    val page: Int?,
    val surahs: IndexList,
    val quarters: IndexList,
) {
    /** These lists, with each one that equals its counterpart in [previous] replaced by that earlier instance. */
    fun reusing(previous: PageLists?): PageLists =
        if (previous == null) {
            this
        } else {
            PageLists(
                page = page,
                surahs = if (surahs == previous.surahs) previous.surahs else surahs,
                quarters = if (quarters == previous.quarters) previous.quarters else quarters,
            )
        }
}

/**
 * State of the index drawer: the surah and quarter lists with the rows of the current page marked, the
 * bookmarks and the reading history. The host reports the page with [showPage]; the index tables are read once.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class IndexViewModel(
    private val mushaf: MushafRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val history: ReadingHistoryRepository,
    logger: Logger,
) : ViewModel() {
    private val logger = logger.withTag("Index")
    private val currentPage = MutableStateFlow<Int?>(null)

    /** Read once, on first use, and shared by the surah and quarter lists. */
    private val indexData =
        viewModelScope.async(start = CoroutineStart.LAZY) {
            attempt("index tables") { MushafIndexData(mushaf.surahs(), mushaf.juzs(), mushaf.quarters()) }
        }
    private val index: Flow<MushafIndexData?> = flow { emit(indexData.await()) }

    private val shownPage: Flow<ShownPage?> =
        currentPage
            .filterNotNull()
            .mapLatest { page -> ShownPage(page, span(page)) }
            .onStart<ShownPage?> { emit(null) }

    /**
     * The index lists with the rows of the current page marked. The page and its span reach the lists together, so
     * a page turn rebuilds them once, after the span is known, and not a first time for the new page with the old
     * span. A list equal to the one before keeps its earlier instance, so its rows can skip recomposition. Away from
     * the main thread: over 400 rows are made and compared at each page turn, most often for a drawer that is closed.
     */
    private val lists: Flow<PageLists?> =
        combine(index, shownPage) { data, shown ->
            data?.let {
                traceSection("IndexState") {
                    PageLists(shown?.number, surahIndex(it, shown?.span), quarterIndex(it, shown?.span))
                }
            }
        }.runningReduce { previous, next -> next?.reusing(previous) }
            .flowOn(Dispatchers.Default)

    // Kept apart from the lists, so turning a page does not look up the bookmarked pages again.
    private val bookmarks: Flow<List<BookmarkSlot>?> =
        bookmarkRepository.bookmarks
            .mapLatest { list -> bookmarkSlots(list) { key -> attempt("page of $key") { mushaf.pageOf(key) } } }
            .onStart<List<BookmarkSlot>?> { emit(null) }

    /**
     * The header surahs and juz of each page listed so far. Every page turn updates the current session, so the
     * pages are looked up once here rather than on every update. Only touched inside [recent]'s `mapLatest`.
     */
    private val pageHeaders = mutableMapOf<Int, Pair<List<Int>, Int>>()

    // One more than is shown, since the current page is left out. A page that cannot be read is left out too, and
    // a history that cannot be read lists nothing rather than failing the drawer.
    private val recent: Flow<List<RecentReading>?> =
        history.sessions
            .map { sessions -> sessions.distinctBy { it.page }.take(RECENT_READINGS + 1) }
            .distinctUntilChanged()
            .mapLatest { sessions ->
                sessions.mapNotNull { session ->
                    pageHeader(session.page)?.let { (surahs, juz) ->
                        RecentReading(
                            id = session.id,
                            startPage = session.startPage,
                            page = session.page,
                            readAt = session.updatedAt,
                            surahs = surahs,
                            juz = juz,
                        )
                    }
                }
            }.onStart<List<RecentReading>?> { emit(null) }
            .catch { e ->
                logger.e(e) { "Could not read the reading history" }
                emit(emptyList())
            }

    // A new bookmark or history entry reuses the lists as they are: only the page rebuilds them.
    val state: StateFlow<IndexUiState> =
        combine(lists, bookmarks, recent) { lists, bookmarks, recent ->
            if (lists == null) {
                IndexUiState.Failed
            } else {
                IndexUiState.Ready(
                    surahs = lists.surahs,
                    quarters = lists.quarters,
                    bookmarks = bookmarks,
                    // Listed once the page is known, so the place being read never shows as a past one.
                    recent =
                        lists.page?.let { page -> recent?.filter { it.page != page }?.take(RECENT_READINGS) },
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), IndexUiState.Loading)

    /** The first and last ayah printed on [page]; `null` when the page cannot be read. */
    private suspend fun span(page: Int): PageSpan? =
        attempt("page $page") { mushaf.page(page).ayahs.map { it.key } }
            ?.takeIf { it.isNotEmpty() }
            ?.let { PageSpan(it.min(), it.max()) }

    /** Marks the surahs and quarters printed on [page] as current. */
    fun showPage(page: Int) {
        currentPage.value = page
    }

    /** Deletes the bookmark [id] (the «تحرير» mode of the الفواصل tab). */
    fun deleteBookmark(id: Long) {
        viewModelScope.launch {
            attempt("deletion of bookmark $id") { bookmarkRepository.delete(id) }
        }
    }

    /** Renames and recolours the bookmark [id], or creates a bookmark when [id] is `null`. */
    fun saveBookmark(
        id: Long?,
        name: String,
        color: BookmarkColor,
    ) {
        viewModelScope.launch {
            attempt("saving of bookmark ${id ?: "(new)"}") {
                if (id == null) bookmarkRepository.create(name, color) else bookmarkRepository.edit(id, name, color)
            }
        }
    }

    /** Removes the session [id] from the reading history (the «تحرير» mode of the الفواصل tab). */
    fun deleteRecent(id: Long) {
        viewModelScope.launch {
            attempt("deletion of reading session $id") { history.delete(id) }
        }
    }

    private suspend fun pageHeader(page: Int): Pair<List<Int>, Int>? =
        pageHeaders[page] ?: attempt("page $page") { mushaf.page(page) }
            ?.let { it.headerSurahs to it.juz }
            ?.also { pageHeaders[page] = it }

    /** Runs [block]; a failure is logged and turns into `null`, so one bad row cannot empty the drawer. */
    private suspend fun <T> attempt(
        what: String,
        block: suspend () -> T,
    ): T? = attemptOrNull(block) { e -> logger.e(e) { "Could not read the $what" } }

    companion object {
        /** How many places آخر القراءات lists. */
        const val RECENT_READINGS = 3

        private const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
