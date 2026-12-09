package io.github.haithamassoli44.quran.ui.reader

import io.github.haithamassoli44.quran.ui.testing.FakeReadingHistoryRepository
import io.github.haithamassoli44.quran.ui.testing.TestClock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal class ReadingSessionTrackerTest {
    private val clock = TestClock()
    private val history = FakeReadingHistoryRepository(clock)
    private val tracker = ReadingSessionTracker(history, clock)

    /** The sessions as start page to last page, most recently read first. */
    private fun sessions() = history.all.map { it.startPage to it.page }

    @Test
    fun turningPagesCarriesOneSessionOn() =
        runTest {
            tracker.onPage(448)
            tracker.onPage(449)
            tracker.onPage(450)
            tracker.onPage(449)

            assertEquals(listOf(448 to 449), sessions())
        }

    @Test
    fun aJumpStartsANewSessionAndKeepsTheOldOne() =
        runTest {
            tracker.onPage(272)
            tracker.onPage(273)
            clock.advanceBy(5.minutes)
            tracker.onJump(502)
            tracker.onPage(502)
            tracker.onPage(503)

            assertEquals(listOf(502 to 503, 272 to 273), sessions())
        }

    @Test
    fun aJumpToTheNextPageIsAPageTurn() =
        runTest {
            tracker.onPage(10)
            tracker.onJump(11)
            tracker.onPage(11)
            tracker.onJump(10)
            tracker.onPage(10)

            assertEquals(listOf(10 to 10), sessions())
        }

    @Test
    fun aJumpThatComesBackBeforeThePageSettlesIsNoJump() =
        runTest {
            tracker.onPage(10)
            tracker.onJump(300)
            tracker.onJump(10)
            tracker.onPage(11)

            assertEquals(listOf(10 to 11), sessions())
        }

    @Test
    fun aGlanceBetweenTwoJumpsIsDropped() =
        runTest {
            tracker.onPage(272)
            clock.advanceBy(5.minutes)
            tracker.onJump(502)
            tracker.onPage(502)
            clock.advanceBy(ReadingSessionTracker.GLANCE - 1.seconds)
            tracker.onJump(451)
            tracker.onPage(451)

            assertEquals(listOf(451 to 451, 272 to 272), sessions())
        }

    @Test
    fun thePageTheReaderOpenedOnIsKeptEvenWhenLeftAtOnce() =
        runTest {
            tracker.onPage(272)
            tracker.onJump(502)
            tracker.onPage(502)

            assertEquals(listOf(502 to 502, 272 to 272), sessions())
        }

    @Test
    fun aPageReadLongEnoughOrTurnedFromIsKept() =
        runTest {
            tracker.onPage(272)
            tracker.onJump(502)
            tracker.onPage(502)
            clock.advanceBy(ReadingSessionTracker.GLANCE)
            tracker.onJump(451)
            tracker.onPage(451)
            tracker.onPage(452)
            tracker.onJump(100)
            tracker.onPage(100)

            assertEquals(listOf(100 to 100, 451 to 452, 502 to 502, 272 to 272), sessions())
        }

    @Test
    fun aGlanceAtAnOlderPlaceDoesNotDeleteIt() =
        runTest {
            tracker.onPage(272)
            clock.advanceBy(5.minutes)
            tracker.onJump(502)
            tracker.onPage(502)
            clock.advanceBy(5.minutes)
            // Back to 272 from the list, then straight on elsewhere: 272 was carried on, not created, so it stays.
            tracker.onJump(272)
            tracker.onPage(272)
            tracker.onJump(1)
            tracker.onPage(1)

            assertEquals(listOf(1 to 1, 272 to 272, 502 to 502), sessions())
        }

    @Test
    fun reopeningTheReaderCarriesOnTheLastSession() =
        runTest {
            tracker.onPage(448)
            tracker.onPage(451)

            val reopened = ReadingSessionTracker(history, clock)
            reopened.onPage(451)
            reopened.onPage(452)

            assertEquals(listOf(448 to 452), sessions())
        }

    @Test
    fun aFailedWriteStartsANewSessionOnTheNextPageRatherThanCarryingOnTheOldOne() =
        runTest {
            tracker.onPage(272)
            tracker.onJump(502)
            history.failing = true
            assertFails { tracker.onPage(502) }
            history.failing = false
            tracker.onPage(503)

            assertEquals(listOf(503 to 503, 272 to 272), sessions())
        }

    @Test
    fun aDeletedSessionIsStartedAgainOnTheNextPage() =
        runTest {
            tracker.onPage(30)
            history.delete(history.all.single().id)
            tracker.onPage(31)

            assertEquals(listOf(31 to 31), sessions())
        }
}
