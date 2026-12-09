package io.github.haithamassoli44.quran.data.bookmarks

import io.github.haithamassoli44.quran.data.db.BookmarkDao
import io.github.haithamassoli44.quran.data.db.BookmarkEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** In-memory [BookmarkDao] with the semantics of the SQL in the real one. */
internal class FakeBookmarkDao(
    initial: List<BookmarkEntity> = emptyList(),
) : BookmarkDao {
    private val rows = MutableStateFlow(initial)

    override fun observeAll(): Flow<List<BookmarkEntity>> = rows

    override suspend fun upsert(bookmark: BookmarkEntity) {
        rows.update { all -> all.filterNot { it.color == bookmark.color } + bookmark }
    }

    override suspend fun delete(color: String): Int {
        var deleted = 0
        rows.update { all ->
            val remaining = all.filterNot { it.color == color }
            deleted = all.size - remaining.size
            remaining
        }
        return deleted
    }
}
