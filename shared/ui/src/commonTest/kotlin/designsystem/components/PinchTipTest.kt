package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class PinchTipTest {
    /** A movement without an end kept drawing the page under the tip for as long as the reader left it there. */
    @Test
    fun theFingersPartAFewTimesAndRest() =
        runTest {
            val spread = Animatable(0f)
            val seen = mutableListOf<Float>()
            withContext(Frames(testScheduler) { seen += spread.value }) {
                withTimeout(10.seconds) { spread.pinch() }
            }
            // From closed to open: each counts once, however many frames it stays there.
            val ends =
                seen.mapNotNull {
                    if (it < 0.01f) {
                        false
                    } else if (it > 0.99f) {
                        true
                    } else {
                        null
                    }
                }
            assertEquals(3, ends.zipWithNext().count { (before, after) -> !before && after })
            assertTrue(
                spread.value in 0.3f..0.7f,
                "They rest at ${spread.value}: two fingers, neither met nor stretched",
            )
        }

    /** Hands out a frame every 16 ms of the test's virtual time and calls [drawn] after it. */
    private class Frames(
        private val time: TestCoroutineScheduler,
        private val drawn: () -> Unit,
    ) : MonotonicFrameClock {
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            delay(FRAME_MILLIS)
            return onFrame(time.currentTime * 1_000_000).also { drawn() }
        }
    }

    private companion object {
        const val FRAME_MILLIS = 16L
    }
}
