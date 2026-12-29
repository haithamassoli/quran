package com.haithamassoli.aywabayan.data.bookmarks

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.db.BookmarkDao
import com.haithamassoli.aywabayan.data.db.BookmarkEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Clock
import kotlin.time.Instant

internal class RoomBookmarkRepository(
    private val dao: BookmarkDao,
    private val clock: Clock = Clock.System,
) : BookmarkRepository {
    override val bookmarks: Flow<List<Bookmark>> =
        dao.observeAll().map { entities -> entities.mapNotNull { it.toBookmark() } }

    override suspend fun place(
        id: Long,
        key: AyahKey,
        source: String?,
    ): BookmarkPlacement {
        require(source == null || source.isNotBlank())
        val placedAt = clock.now().toEpochMilliseconds()
        dao.place(id, key.surah, key.ayah, placedAt, source)
        return BookmarkPlacement(key, Instant.fromEpochMilliseconds(placedAt), source)
    }

    override suspend fun unplace(id: Long) {
        dao.unplace(id)
    }

    override suspend fun putBack(
        id: Long,
        before: BookmarkPlacement?,
        after: BookmarkPlacement?,
    ): Boolean =
        dao.putBack(
            id,
            surah = before?.key?.surah,
            ayah = before?.key?.ayah,
            placedAt = before?.placedAt?.toEpochMilliseconds(),
            source = before?.source,
            surahNow = after?.key?.surah,
            ayahNow = after?.key?.ayah,
            placedAtNow = after?.placedAt?.toEpochMilliseconds(),
            sourceNow = after?.source,
        ) > 0

    override suspend fun create(
        name: String?,
        color: BookmarkColor,
    ): Long = dao.insert(BookmarkEntity(name = name.cleaned(), color = color.storageId))

    override suspend fun edit(
        id: Long,
        name: String?,
        color: BookmarkColor,
    ) {
        dao.edit(id, name.cleaned(), color.storageId)
    }

    override suspend fun delete(id: Long) {
        dao.delete(id)
    }

    private fun String?.cleaned(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

    // A row of an unknown colour (written by a newer version) is skipped rather than failing the whole list; one
    // that does not point at an existing ayah is listed as not placed.
    private fun BookmarkEntity.toBookmark(): Bookmark? {
        val color = BookmarkColor.fromStorageId(color) ?: return null
        val key = if (surah != null && ayah != null) AyahKey.of(surah, ayah) else null
        val placedAt = placedAt?.let(Instant::fromEpochMilliseconds)
        val placement = if (key != null && placedAt != null) BookmarkPlacement(key, placedAt, source) else null
        return Bookmark(id, name, color, placement)
    }
}
