package com.haithamassoli.aywabayan.ui.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.mushaf.SurahEntry

/** The state of [TafsirSearch] on screen. */
@Immutable
internal class TafsirsFound(
    val state: TafsirSearchUiState,
    val books: SearchedBooks,
    val filters: TafsirFilters,
    val surahs: List<SurahEntry>,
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

    /** Nothing was found, nothing is on its way, and it was not the reader who left words out. */
    val addNothing: Boolean = found != null && found.matches.isEmpty() && found.asked.widened && books.preparing == 0

    /** What was searched, the same while its results are on their way, as they come and when more of them do. */
    val request: String = (found?.asked ?: (state as? TafsirSearchUiState.Loading)?.asked).toString()
}

@Composable
internal fun TafsirSearch.collect(): TafsirsFound {
    val state by state.collectAsStateWithLifecycle()
    val books by books.collectAsStateWithLifecycle()
    val filters by filters.collectAsStateWithLifecycle()
    val surahs by surahs.collectAsStateWithLifecycle()
    return remember(state, books, filters, surahs) { TafsirsFound(state, books, filters, surahs) }
}
