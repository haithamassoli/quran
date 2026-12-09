package io.github.haithamassoli44.quran.data.bookmarks

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.data.db.BookmarkDao
import io.github.haithamassoli44.quran.data.db.BookmarkEntity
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
    ) {
        dao.place(id, key.surah, key.ayah, clock.now().toEpochMilliseconds())
    }

    override suspend fun unplace(id: Long) {
        dao.unplace(id)
    }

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
        val placement = if (key != null && placedAt != null) BookmarkPlacement(key, placedAt) else null
        return Bookmark(id, name, color, placement)
    }
}
