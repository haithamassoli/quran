package io.github.haithamassoli44.quran.ui.testing

import io.github.haithamassoli44.quran.data.history.BegunSession
import io.github.haithamassoli44.quran.data.history.ReadingHistoryRepository
import io.github.haithamassoli44.quran.data.history.ReadingSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.time.Clock

/** In-memory [ReadingHistoryRepository] with the semantics of the Room one, timed by [clock]. */
internal class FakeReadingHistoryRepository(
    private val clock: Clock = TestClock(),
) : ReadingHistoryRepository {
    private val state = MutableStateFlow<List<ReadingSession>>(emptyList())
    private var nextId = 1L

    /** Every session now, most recently read first. */
    val all: List<ReadingSession> get() = state.value.sortedForDisplay()

    var failing = false

    /** Fails to read too while [failing], like a broken database. */
    override val sessions: Flow<List<ReadingSession>> =
        state.map { sessions ->
            check(!failing) { "database unavailable" }
            sessions.sortedForDisplay()
        }

    override suspend fun begin(page: Int): BegunSession {
        check(!failing) { "database unavailable" }
        val existing = all.firstOrNull { it.page == page }
        if (existing != null) {
            moveTo(existing.id, page)
            return BegunSession(existing.id, created = false)
        }
        val id = nextId++
        state.update { it + ReadingSession(id, page, page, clock.now()) }
        return BegunSession(id, created = true)
    }

    override suspend fun moveTo(
        id: Long,
        page: Int,
    ): Boolean {
        check(!failing) { "database unavailable" }
        if (state.value.none { it.id == id }) return false
        state.update { all -> all.map { if (it.id == id) it.copy(page = page, updatedAt = clock.now()) else it } }
        return true
    }

    override suspend fun delete(id: Long) {
        check(!failing) { "database unavailable" }
        state.update { all -> all.filterNot { it.id == id } }
    }

    private fun List<ReadingSession>.sortedForDisplay() =
        sortedWith(compareByDescending<ReadingSession> { it.updatedAt }.thenByDescending { it.id })
}
