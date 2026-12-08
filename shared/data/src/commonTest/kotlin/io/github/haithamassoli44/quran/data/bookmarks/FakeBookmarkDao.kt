package io.github.haithamassoli44.quran.data.bookmarks

import io.github.haithamassoli44.quran.data.db.BookmarkDao
import io.github.haithamassoli44.quran.data.db.BookmarkEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** In-memory [BookmarkDao] with the semantics of the SQL in the real one. */
internal class FakeBookmarkDao(
    initial: List<BookmarkEntity> = emptyList(),
) : BookmarkDao {
    private val rows = MutableStateFlow(initial)

    override fun observeAll(): Flow<List<BookmarkEntity>> =
        rows.map { all ->
            all.sortedWith(compareByDescending<BookmarkEntity> { it.createdAt }.thenBy { it.surah }.thenBy { it.ayah })
        }

    override fun observeExists(
        surah: Int,
        ayah: Int,
    ): Flow<Boolean> = rows.map { all -> all.any { it.surah == surah && it.ayah == ayah } }.distinctUntilChanged()

    override suspend fun insert(bookmark: BookmarkEntity) {
        rows.update { all ->
            if (all.any { it.surah == bookmark.surah && it.ayah == bookmark.ayah }) all else all + bookmark
        }
    }

    override suspend fun delete(
        surah: Int,
        ayah: Int,
    ): Int {
        var deleted = 0
        rows.update { all ->
            val remaining = all.filterNot { it.surah == surah && it.ayah == ayah }
            deleted = all.size - remaining.size
            remaining
        }
        return deleted
    }
}
