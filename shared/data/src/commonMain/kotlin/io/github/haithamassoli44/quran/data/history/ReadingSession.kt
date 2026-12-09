package io.github.haithamassoli44.quran.data.history

import kotlin.time.Instant

/**
 * A stretch of reading (جلسة قراءة): the reader arrived on [startPage], turned pages from there and was last
 * on [page], at [updatedAt]. Turning pages carries a session on; jumping elsewhere (from the index, a bookmark
 * or the page slider) starts another one, so the history lists the places the reader went to rather than
 * every page turned.
 */
data class ReadingSession(
    val id: Long,
    val startPage: Int,
    val page: Int,
    val updatedAt: Instant,
)

/** The session [ReadingHistoryRepository.begin] carries on, and whether it was [created] for the call. */
data class BegunSession(
    val id: Long,
    val created: Boolean,
)
