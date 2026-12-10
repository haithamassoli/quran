package com.haithamassoli.aywabayan.data.history

import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.data.db.ReadingSessionDao
import com.haithamassoli.aywabayan.data.db.ReadingSessionEntity
import com.haithamassoli.aywabayan.data.history.ReadingHistoryRepository.Companion.MAX_SESSIONS
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Clock
import kotlin.time.Instant

internal class RoomReadingHistoryRepository(
    private val dao: ReadingSessionDao,
    private val clock: Clock = Clock.System,
) : ReadingHistoryRepository {
    override val sessions: Flow<List<ReadingSession>> =
        dao.observeAll().map { entities -> entities.mapNotNull { it.toSession() } }

    override suspend fun begin(page: Int): BegunSession {
        require(Mushaf.isValidPage(page)) { "No page $page" }
        val now = clock.now().toEpochMilliseconds()
        val existing = dao.findOnPage(page)
        if (existing != null && dao.moveTo(existing, page, now) > 0) return BegunSession(existing, created = false)
        val id = dao.insert(ReadingSessionEntity(startPage = page, page = page, updatedAt = now))
        dao.deleteAllBut(MAX_SESSIONS)
        return BegunSession(id, created = true)
    }

    override suspend fun moveTo(
        id: Long,
        page: Int,
    ): Boolean {
        require(Mushaf.isValidPage(page)) { "No page $page" }
        return dao.moveTo(id, page, clock.now().toEpochMilliseconds()) > 0
    }

    override suspend fun delete(id: Long) {
        dao.delete(id)
    }

    // A row with a page this mushaf does not have cannot have been written by this class; skip it rather than
    // fail the whole list.
    private fun ReadingSessionEntity.toSession(): ReadingSession? =
        if (Mushaf.isValidPage(startPage) && Mushaf.isValidPage(page)) {
            ReadingSession(id, startPage, page, Instant.fromEpochMilliseconds(updatedAt))
        } else {
            null
        }
}
