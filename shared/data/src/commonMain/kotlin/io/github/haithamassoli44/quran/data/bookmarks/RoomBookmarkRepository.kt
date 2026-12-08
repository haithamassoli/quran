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

    override fun isBookmarked(key: AyahKey): Flow<Boolean> = dao.observeExists(key.surah, key.ayah)

    override suspend fun add(key: AyahKey) {
        dao.insert(BookmarkEntity(key.surah, key.ayah, clock.now().toEpochMilliseconds()))
    }

    override suspend fun remove(key: AyahKey) {
        dao.delete(key.surah, key.ayah)
    }

    override suspend fun toggle(key: AyahKey): Boolean {
        val removed = dao.delete(key.surah, key.ayah) > 0
        if (!removed) add(key)
        return !removed
    }

    // A row that does not point at an existing ayah cannot have been written by this class; skip it
    // rather than fail the whole list.
    private fun BookmarkEntity.toBookmark(): Bookmark? =
        AyahKey.of(surah, ayah)?.let { Bookmark(it, Instant.fromEpochMilliseconds(createdAt)) }
}
