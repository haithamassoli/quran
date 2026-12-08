package io.github.haithamassoli44.quran.ui.testing

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.data.bookmarks.Bookmark
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.time.Instant

internal class FakeBookmarkRepository(
    initial: List<AyahKey> = emptyList(),
) : BookmarkRepository {
    private val state = MutableStateFlow(initial.map { Bookmark(it, Instant.fromEpochMilliseconds(0)) })

    val keys: List<AyahKey> get() = state.value.map { it.key }

    override val bookmarks: Flow<List<Bookmark>> = state

    override fun isBookmarked(key: AyahKey): Flow<Boolean> =
        state
            .map { all ->
                all.any {
                    it.key == key
                }
            }.distinctUntilChanged()

    override suspend fun add(key: AyahKey) {
        state.update { all ->
            if (all.any { it.key == key }) all else listOf(Bookmark(key, Instant.fromEpochMilliseconds(0))) + all
        }
    }

    override suspend fun remove(key: AyahKey) {
        state.update { all -> all.filterNot { it.key == key } }
    }

    override suspend fun toggle(key: AyahKey): Boolean {
        val wasBookmarked = state.value.any { it.key == key }
        if (wasBookmarked) remove(key) else add(key)
        return !wasBookmarked
    }
}
