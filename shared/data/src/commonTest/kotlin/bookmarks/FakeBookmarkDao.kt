package com.haithamassoli.aywabayan.data.bookmarks

import com.haithamassoli.aywabayan.data.db.BookmarkDao
import com.haithamassoli.aywabayan.data.db.BookmarkEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** In-memory [BookmarkDao] with the semantics of the SQL in the real one. */
internal class FakeBookmarkDao(
    initial: List<BookmarkEntity> = emptyList(),
) : BookmarkDao {
    private val rows = MutableStateFlow(initial)
    private var lastId = initial.maxOfOrNull { it.id } ?: 0

    override fun observeAll(): Flow<List<BookmarkEntity>> = rows

    override suspend fun insert(bookmark: BookmarkEntity): Long {
        val id = ++lastId
        rows.update { it + bookmark.copy(id = id) }
        return id
    }

    override suspend fun place(
        id: Long,
        surah: Int,
        ayah: Int,
        placedAt: Long,
        source: String?,
    ) = change(id) { it.copy(surah = surah, ayah = ayah, placedAt = placedAt, source = source) }

    override suspend fun unplace(id: Long) =
        change(id) { it.copy(surah = null, ayah = null, placedAt = null, source = null) }

    override suspend fun putBack(
        id: Long,
        surah: Int?,
        ayah: Int?,
        placedAt: Long?,
        source: String?,
        surahNow: Int?,
        ayahNow: Int?,
        placedAtNow: Long?,
        sourceNow: String?,
    ): Int {
        val untouched =
            rows.value.any {
                it.id == id && it.surah == surahNow && it.ayah == ayahNow &&
                    it.placedAt == placedAtNow && it.source == sourceNow
            }
        if (!untouched) return 0
        change(id) { it.copy(surah = surah, ayah = ayah, placedAt = placedAt, source = source) }
        return 1
    }

    override suspend fun edit(
        id: Long,
        name: String?,
        color: String,
    ) = change(id) { it.copy(name = name, color = color) }

    override suspend fun delete(id: Long) {
        rows.update { all -> all.filterNot { it.id == id } }
    }

    private fun change(
        id: Long,
        transform: (BookmarkEntity) -> BookmarkEntity,
    ) {
        rows.update { all -> all.map { if (it.id == id) transform(it) else it } }
    }
}
