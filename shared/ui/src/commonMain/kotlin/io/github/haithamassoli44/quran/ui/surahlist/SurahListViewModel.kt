package io.github.haithamassoli44.quran.ui.surahlist

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.haithamassoli44.quran.core.SurahInfo
import io.github.haithamassoli44.quran.core.searchSurahs
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class SurahListViewModel(
    bookmarkRepository: BookmarkRepository,
) : ViewModel() {
    /** The text in the search field. Held as snapshot state so typing never lags behind a flow round trip. */
    var query: String by mutableStateOf("")
        private set

    /** The surahs matching [query], in mushaf order; all of them while the query is blank. */
    val surahs: List<SurahInfo> by derivedStateOf { searchSurahs(query) }

    /** Numbers of the surahs that contain at least one bookmark. */
    val bookmarkedSurahs: StateFlow<Set<Int>> =
        bookmarkRepository.bookmarks
            .map { bookmarks -> bookmarks.mapTo(mutableSetOf()) { it.key.surah } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    fun onQueryChange(value: String) {
        query = value
    }

    private companion object {
        // Keeps the upstream alive across configuration changes.
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
