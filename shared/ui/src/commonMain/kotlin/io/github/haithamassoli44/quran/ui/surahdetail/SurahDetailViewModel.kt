package io.github.haithamassoli44.quran.ui.surahdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.SurahInfo
import io.github.haithamassoli44.quran.core.Surahs
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SurahDetailViewModel(
    surahNumber: Int,
    private val bookmarkRepository: BookmarkRepository,
    logger: Logger,
) : ViewModel() {
    private val logger = logger.withTag("SurahDetail")

    /** The surah on screen, or `null` when the screen was opened with a number outside `1..114`. */
    val surah: SurahInfo? = Surahs.get(surahNumber)

    // A surah is bookmarked at its first ayah.
    private val bookmarkKey: AyahKey? = AyahKey.of(surahNumber, 1)

    val isBookmarked: StateFlow<Boolean> =
        (bookmarkKey?.let(bookmarkRepository::isBookmarked) ?: flowOf(false))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), initialValue = false)

    init {
        if (surah == null) this.logger.w { "Opened with a surah number that does not exist: $surahNumber" }
    }

    fun toggleBookmark() {
        val key = bookmarkKey ?: return
        viewModelScope.launch {
            val bookmarked = bookmarkRepository.toggle(key)
            logger.d { "Bookmark on $key is now ${if (bookmarked) "set" else "removed"}" }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
