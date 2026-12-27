package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class LoopClockTest {
    private val line = LoopClock.Hand(LINE_STEP_MILLIS.milliseconds)
    private val cloud = LoopClock.Hand(CLOUD_STEP_MILLIS.milliseconds)

    @Test
    fun everyFrameIsAStepOfTheFastestHandAndTheOthersStepOnlyInThose() =
        runTest {
            val frames = mutableListOf<Pair<Float, Float>>()
            val screen = Screen(testScheduler) { frames += line.seconds to cloud.seconds }
            val clock = LoopClock(testTimeSource)
            backgroundScope.launch(screen) { clock.run(cloud) }
            advanceTimeBy(1_000)
            frames.zipWithNext { (_, before), (_, after) -> assertTrue(after > before) }

            // It joins between two steps of the other.
            backgroundScope.launch(screen) { clock.run(line) }
            advanceTimeBy(1_000)
            val together = frames.filter { it.first > 0 }
            together.zipWithNext { (before, _), (after, _) -> assertTrue(after > before) }
            assertTrue(together.distinctBy { it.second }.size in 2..<together.size)
        }

    @Test
    fun aHandGoesOnWhereItStoppedAndTheOthersGoOnWithoutIt() =
        runTest {
            val screen = Screen(testScheduler)
            val clock = LoopClock(testTimeSource)
            // The first to run drives the other one too.
            val first = backgroundScope.launch(screen) { clock.run(line) }
            backgroundScope.launch(screen) { clock.run(cloud) }
            advanceTimeBy(1_000)
            first.cancel()
            val stopped = line.seconds
            advanceTimeBy(60_000)
            assertEquals(stopped, line.seconds)
            assertEquals(61f, cloud.seconds, absoluteTolerance = 0.2f)

            backgroundScope.launch(screen) { clock.run(line) }
            advanceTimeBy(1_000)
            assertEquals(stopped + 1, line.seconds, absoluteTolerance = 0.2f)
        }

    /** On iOS a frame comes back only once the window is drawn. */
    @Test
    fun theTimeAFrameTakesToDrawIsPartOfTheStep() =
        runTest {
            val clock = LoopClock(testTimeSource)
            var steps = 0
            backgroundScope.launch(Screen(testScheduler, drawing = 12) { steps++ }) { clock.run(line) }
            advanceTimeBy(1_000)
            assertEquals(1_000f / (2 * FRAME_MILLIS), steps.toFloat(), absoluteTolerance = 2f)
        }

    @Test
    fun aWindowThatGetsNoFramesDoesNotStopAnother() =
        runTest {
            val clock = LoopClock(testTimeSource)
            // The first to run: one loop for both windows would wait for its next frame here.
            backgroundScope.launch(Covered) { clock.run(line) }
            backgroundScope.launch(Screen(testScheduler)) { clock.run(cloud) }
            advanceTimeBy(1_000)
            assertEquals(1f, cloud.seconds, absoluteTolerance = 0.2f)
        }

    /** The frames of a window with another one over it: Compose hands none out until it is seen again. */
    private object Covered : MonotonicFrameClock {
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = awaitCancellation()
    }

    /**
     * Hands a frame every 16 ms of the test's virtual time to whoever waits for one, takes [drawing] milliseconds for it
     * and calls [drawn].
     */
    private class Screen(
        private val time: TestCoroutineScheduler,
        private val drawing: Long = 0,
        private val drawn: () -> Unit = {},
    ) : MonotonicFrameClock {
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            delay(FRAME_MILLIS - time.currentTime % FRAME_MILLIS)
            return onFrame(time.currentTime * 1_000_000).also {
                delay(drawing)
                drawn()
            }
        }
    }

    private companion object {
        const val FRAME_MILLIS = 16L
    }
}
