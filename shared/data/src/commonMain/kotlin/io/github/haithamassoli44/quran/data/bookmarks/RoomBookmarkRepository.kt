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
        dao.observeAll().map { entities -> entities.mapNotNull { it.toBookmark() }.sortedBy { it.color } }

    override suspend fun place(
        color: BookmarkColor,
        key: AyahKey,
    ) {
        dao.upsert(BookmarkEntity(color.storageId, key.surah, key.ayah, clock.now().toEpochMilliseconds()))
    }

    override suspend fun remove(color: BookmarkColor) {
        dao.delete(color.storageId)
    }

    // A row of an unknown colour (written by a newer version) or one that does not point at an existing ayah
    // is skipped rather than failing the whole list.
    private fun BookmarkEntity.toBookmark(): Bookmark? {
        val color = BookmarkColor.fromStorageId(color) ?: return null
        val key = AyahKey.of(surah, ayah) ?: return null
        return Bookmark(color, key, Instant.fromEpochMilliseconds(placedAt))
    }
}
