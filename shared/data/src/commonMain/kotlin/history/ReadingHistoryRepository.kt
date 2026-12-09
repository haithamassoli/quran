package io.github.haithamassoli44.quran.data.history

import kotlinx.coroutines.flow.Flow

/**
 * Where the reader has been reading (آخر القراءات), persisted on the device as [ReadingSession]s. Only the
 * [MAX_SESSIONS] most recent are kept.
 */
interface ReadingHistoryRepository {
    /** Every kept session, most recently read first. Emits again whenever one changes. */
    val sessions: Flow<List<ReadingSession>>

    /**
     * The reader arrived on [page]. Carries on the session that was last on [page], if there is one, so that
     * coming back to a place does not list it twice; starts a new session otherwise.
     */
    suspend fun begin(page: Int): BegunSession

    /** The reader turned to [page] in the session [id]. Returns `false` when that session no longer exists. */
    suspend fun moveTo(
        id: Long,
        page: Int,
    ): Boolean

    /** Deletes the session [id]. */
    suspend fun delete(id: Long)

    companion object {
        /** How many sessions are kept; the drawer lists only a few, the rest makes up for deleted ones. */
        const val MAX_SESSIONS = 20
    }
}
