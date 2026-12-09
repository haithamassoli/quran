package io.github.haithamassoli44.quran.ui.reader

import io.github.haithamassoli44.quran.data.history.ReadingHistoryRepository
import kotlin.math.abs
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Turns the pages the reader rests on into reading sessions (آخر القراءات), the way Quran for Android does:
 * turning pages carries the current session on, and a jump ([onJump]: the index, a bookmark, the page slider)
 * starts a new one on the page it lands on. A session that a jump created and that another jump left within
 * [GLANCE], without a page turned, was only a glance and is dropped, so looking things up does not push real
 * reading off the list. The page the reader opened the app on is never a glance: it is where they were.
 *
 * Not thread-safe: the reader calls it from the main thread only.
 */
internal class ReadingSessionTracker(
    private val history: ReadingHistoryRepository,
    private val clock: Clock = Clock.System,
) {
    private class Session(
        val id: Long,
        /** Whether [ReadingHistoryRepository.begin] created it, rather than carrying on an older one. */
        val created: Boolean,
        /** Whether a jump led here, rather than opening the reader. */
        val byJump: Boolean,
        val startedAt: Instant,
        val page: Int,
        val turned: Boolean,
    )

    private var session: Session? = null
    private var jumped = false

    /** The page last passed to [onPage], set before its writes, so a jump during them compares with it. */
    private var lastPage: Int? = null

    /**
     * The reader is about to jump to [target]. The next page recorded starts a new session, unless [target] is
     * the current page or next to it, which is no different from turning a page.
     */
    fun onJump(target: Int) {
        val page = lastPage ?: return
        jumped = abs(target - page) > 1
    }

    /** The reader rests on [page]. */
    suspend fun onPage(page: Int) {
        val current = session
        val afterJump = jumped
        jumped = false
        lastPage = page
        // Until the writes below succeed there is no session: if one fails, the next page starts a new session
        // rather than carrying on the wrong one.
        session = null
        when {
            current == null -> {
                begin(page, byJump = false)
            }

            afterJump -> {
                if (current.isGlance()) history.delete(current.id)
                begin(page, byJump = true)
            }

            page == current.page -> {
                session = current
            }

            history.moveTo(current.id, page) -> {
                session = Session(current.id, current.created, current.byJump, current.startedAt, page, turned = true)
            }

            // The reader deleted the session from the drawer meanwhile.
            else -> {
                begin(page, byJump = false)
            }
        }
    }

    private suspend fun begin(
        page: Int,
        byJump: Boolean,
    ) {
        val begun = history.begin(page)
        session = Session(begun.id, begun.created, byJump, clock.now(), page, turned = false)
    }

    // A session carried on from before is never dropped: it holds earlier reading.
    private fun Session.isGlance(): Boolean = byJump && created && !turned && clock.now() - startedAt < GLANCE

    companion object {
        /** A session left this soon after a jump, without a page turned, was only a glance. */
        val GLANCE = 15.seconds
    }
}
