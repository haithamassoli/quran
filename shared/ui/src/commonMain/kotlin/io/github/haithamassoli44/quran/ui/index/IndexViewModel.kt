package io.github.haithamassoli44.quran.ui.index

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.SurahEntry
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkRepository
import io.github.haithamassoli44.quran.data.mushaf.MushafRepository
import io.github.haithamassoli44.quran.data.study.StudyRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/** What the index drawer shows. */
internal sealed interface IndexUiState {
    data object Loading : IndexUiState

    /** The index tables could not be read (the data pack is broken). */
    data object Failed : IndexUiState

    data class Ready(
        val surahs: IndexList,
        val quarters: IndexList,
        /** The ayahs the reader starred, newest first; `null` while they load. */
        val starred: List<StarredAyah>?,
    ) : IndexUiState
}

/** A row of the «مميزة بنجمة» tab. */
internal data class StarredAyah(
    val key: AyahKey,
    val surah: SurahEntry,
    val page: Int,
    /** Uthmani text of the ayah, `null` when the study database does not have it. */
    val text: String?,
)

/**
 * State of the index drawer: the surah and quarter lists with the rows of the current page marked, and the
 * starred ayahs. The host reports the page with [showPage]; the index tables are read once.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class IndexViewModel(
    private val mushaf: MushafRepository,
    bookmarks: BookmarkRepository,
    private val study: StudyRepository,
    logger: Logger,
) : ViewModel() {
    private val logger = logger.withTag("Index")
    private val currentPage = MutableStateFlow<Int?>(null)

    /** Read once, on first use, and shared by the lists and the starred tab. */
    private val indexData =
        viewModelScope.async(start = CoroutineStart.LAZY) {
            attempt("index tables") { MushafIndexData(mushaf.surahs(), mushaf.juzs(), mushaf.quarters()) }
        }
    private val index: Flow<MushafIndexData?> = flow { emit(indexData.await()) }

    private val span: Flow<PageSpan?> =
        currentPage
            .filterNotNull()
            .mapLatest { page -> attempt("page $page") { mushaf.page(page).ayahs.map { it.key } } }
            .map { keys -> keys?.takeIf { it.isNotEmpty() }?.let { PageSpan(it.min(), it.max()) } }
            .onStart { emit(null) }

    // Kept apart from [span], so turning a page does not look up every starred ayah again.
    private val starred: Flow<List<StarredAyah>?> =
        combine(index, bookmarks.bookmarks) { data, list -> data to list.map { it.key } }
            .mapLatest { (data, keys) -> data?.let { starredAyahs(keys, it) } }
            .onStart { emit(null) }

    val state: StateFlow<IndexUiState> =
        combine(index, span, starred) { data, span, starred ->
            if (data == null) {
                IndexUiState.Failed
            } else {
                IndexUiState.Ready(
                    surahs = surahIndex(data, span),
                    quarters = quarterIndex(data, span),
                    starred = starred,
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), IndexUiState.Loading)

    /** Marks the surahs and quarters printed on [page] as current. */
    fun showPage(page: Int) {
        currentPage.value = page
    }

    private suspend fun starredAyahs(
        keys: List<AyahKey>,
        data: MushafIndexData,
    ): List<StarredAyah> {
        val surahs = data.surahs.associateBy { it.number }
        return keys.mapNotNull { key ->
            val page = attempt("page of $key") { mushaf.pageOf(key) } ?: return@mapNotNull null
            StarredAyah(
                key = key,
                surah = surahs.getValue(key.surah),
                page = page,
                text = attempt("text of $key") { study.ayah(key)?.textUthmani },
            )
        }
    }

    /** Runs [block]; a failure is logged and turns into `null`, so one bad row cannot empty the drawer. */
    private suspend fun <T> attempt(
        what: String,
        block: suspend () -> T,
    ): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.e(e) { "Could not read the $what" }
            null
        }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
