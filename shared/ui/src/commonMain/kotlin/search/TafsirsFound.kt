package com.haithamassoli.aywabayan.ui.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.mushaf.SurahEntry
import com.haithamassoli.aywabayan.data.pack.DataPack
import com.haithamassoli.aywabayan.data.pack.DataPackState
import org.koin.compose.koinInject

/** The state of [TafsirSearch] on screen. */
@Immutable
internal class TafsirsFound(
    val state: TafsirSearchUiState,
    val books: SearchedBooks,
    val filters: TafsirFilters,
    val surahs: List<SurahEntry>,
    /** The books of the app are in place; until then nothing can be said to be missing from them. */
    val booksInPlace: Boolean,
) {
    private val found = state as? TafsirSearchUiState.Found
    val topics: List<TopicHit> = found?.topics.orEmpty()

    /** Whether there were words to search the tafsirs for. */
    val searched: Boolean = state != TafsirSearchUiState.Idle

    /** The groups these results add. */
    val kinds: List<SearchSectionKind> =
        listOfNotNull(
            SearchSectionKind.TOPICS.takeIf { topics.isNotEmpty() },
            SearchSectionKind.TAFSIRS.takeIf { searched },
        )

    /** Books are missing from what was found. */
    val onTheWay: Boolean = !booksInPlace || books.preparing > 0

    /** Nothing was found, nothing is on its way, and it was not the reader who left words out. */
    val addNothing: Boolean = found != null && found.matches.isEmpty() && found.asked.widened && !onTheWay

    /** What was searched, the same while its results are on their way, as they come and when more of them do. */
    val request: String = (found?.asked ?: (state as? TafsirSearchUiState.Loading)?.asked).toString()
}

@Composable
internal fun TafsirSearch.collect(): TafsirsFound {
    val state by state.collectAsStateWithLifecycle()
    val books by books.collectAsStateWithLifecycle()
    val filters by filters.collectAsStateWithLifecycle()
    val surahs by surahs.collectAsStateWithLifecycle()
    val study by koinInject<DataPack>().study.collectAsStateWithLifecycle()
    val booksInPlace = study == DataPackState.Ready
    return remember(state, books, filters, surahs, booksInPlace) {
        TafsirsFound(state, books, filters, surahs, booksInPlace)
    }
}
