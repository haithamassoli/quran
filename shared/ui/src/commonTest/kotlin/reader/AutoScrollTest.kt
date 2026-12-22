package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AutoScrollTest {
    private val scroll = AutoScroll(LazyListState())

    @Test
    fun verticalReadingAndTextPagesOfferPlaybackAndItStartsPaused() {
        assertNull(ReaderPosition(ReadingAnchor(0), vertical = false).autoScroll)
        assertEquals(false, ReaderPosition(ReadingAnchor(0), vertical = true).autoScroll?.playing)
        val text = ReaderPosition(ReadingAnchor(0), vertical = false, textPages = true).autoScroll
        assertEquals(false, text?.playing)
        // Nothing to scroll until the page on screen has its list.
        text?.start()
        assertEquals(false, text?.playing)
    }

    @Test
    fun normalSpeedIsOnePagePerMinuteRegardlessOfFramesAndDensity() {
        assertEquals(1200f, scroll.distance(1200, 20_000_000) * 3000, 0.001f)
        assertEquals(2400f, scroll.distance(2400, 10_000_000) * 6000, 0.001f)
        assertEquals(scroll.distance(1200, 100_000_000), scroll.distance(1200, 5_000_000_000))
    }

    @Test
    fun theNextSessionKeepsThePace() {
        val pace = mutableIntStateOf(AutoScroll.NORMAL)
        ReaderPosition(ReadingAnchor(0), vertical = true, pace).autoScroll?.changeSpeed(faster = true)
        assertEquals(15, ReaderPosition(ReadingAnchor(9), vertical = true, pace).autoScroll?.speed)
    }

    @Test
    fun speedChangesInHalfStepsAndStopsAtBothLimits() {
        scroll.changeSpeed(faster = false)
        assertFalse(scroll.canSlow)
        assertTrue(scroll.canSpeedUp)
        scroll.changeSpeed(faster = false)
        assertEquals(0.5f, scroll.distance(600, 100_000_000), 0.0001f)
        scroll.changeSpeed(faster = true)
        assertEquals(1f, scroll.distance(600, 100_000_000), 0.0001f)
        repeat(10) { scroll.changeSpeed(faster = true) }
        assertEquals(3f, scroll.distance(600, 100_000_000), 0.0001f)
        assertFalse(scroll.canSpeedUp)
        assertTrue(scroll.canSlow)
    }

    @Test
    fun aPageThatStandsStillKeepsItsTimeAndAsksForNoFrames() =
        runTest {
            val page = StillPage(height = 1200, screen = 600)
            val frames = Frames(testScheduler)
            val scroll = AutoScroll(page).also { it.start() }
            launch(frames) { scroll.run() }
            advanceTimeBy(29_900)
            assertEquals(0, page.turns)
            advanceTimeBy(200)
            assertEquals(1, page.turns)
            assertTrue(frames.count < 10, "${frames.count} frames for half a minute in which nothing moved")
            scroll.stop()
        }

    @Test
    fun aFasterPaceShortensOnlyWhatIsLeftOfTheWait() =
        runTest {
            val page = StillPage(height = 1200, screen = 600)
            val scroll = AutoScroll(page).also { it.start() }
            launch(Frames(testScheduler)) { scroll.run() }
            advanceTimeBy(10_000)
            repeat(2) { scroll.changeSpeed(faster = true) }
            Snapshot.sendApplyNotifications()
            // Two thirds of the half minute were left, read twice as fast.
            advanceTimeBy(9_900)
            assertEquals(0, page.turns)
            advanceTimeBy(200)
            assertEquals(1, page.turns)
            scroll.stop()
        }

    @Test
    fun aFingerOnThePagesEndsTheWait() =
        runTest {
            val page = StillPage(height = 1200, screen = 600)
            val scroll = AutoScroll(page).also { it.start() }
            launch(Frames(testScheduler)) { scroll.run() }
            advanceTimeBy(10_000)
            page.interrupted = true
            Snapshot.sendApplyNotifications()
            advanceTimeBy(100)
            assertFalse(scroll.playing)
            assertEquals(0, page.turns)
        }

    @Test
    fun textMadeSmallerKeepsTheShareAlreadyRead() =
        runTest {
            val page = StillPage(height = 1200, screen = 1200)
            val scroll = AutoScroll(page).also { it.start() }
            launch(Frames(testScheduler)) { scroll.run() }
            advanceTimeBy(45_000)
            page.height = 800
            page.screen = 800
            Snapshot.sendApplyNotifications()
            // Three quarters of its minute were read, of the smaller page as much as of the larger.
            advanceTimeBy(14_900)
            assertEquals(0, page.turns)
            advanceTimeBy(300)
            assertEquals(1, page.turns)
            scroll.stop()
        }

    @Test
    fun aPageOpenedDuringTheWaitGetsItsWholeTime() =
        runTest {
            val page = StillPage(height = 1200, screen = 600)
            val scroll = AutoScroll(page).also { it.start() }
            launch(Frames(testScheduler)) { scroll.run() }
            advanceTimeBy(20_000)
            page.list = LazyListState()
            Snapshot.sendApplyNotifications()
            advanceTimeBy(29_900)
            assertEquals(0, page.turns)
            advanceTimeBy(300)
            assertEquals(1, page.turns)
            scroll.stop()
        }

    /** A page of text whose end is on screen: [turns] counts how often the session opened the page after it. */
    private class StillPage(
        height: Int,
        screen: Int,
    ) : ScrollSurface {
        var height by mutableIntStateOf(height)
        var screen by mutableIntStateOf(screen)
        override var list by mutableStateOf(LazyListState())
        override val hasNext = true
        override var interrupted by mutableStateOf(false)
        var turns = 0
            private set

        override fun pageHeight(list: LazyListState) = height

        override fun dwell(list: LazyListState) = screen.toFloat()

        override suspend fun next(): Boolean {
            turns++
            return true
        }
    }

    /** Frames at 60 Hz of the test's virtual time, counted. */
    private class Frames(
        private val time: TestCoroutineScheduler,
    ) : MonotonicFrameClock {
        var count = 0
            private set

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            delay(16)
            count++
            return onFrame(time.currentTime * 1_000_000)
        }
    }
}
