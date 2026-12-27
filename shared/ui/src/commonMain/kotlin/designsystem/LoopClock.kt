package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * The clock of the decorations that move for as long as a voice is heard. That can be hours, so it asks for few frames:
 *
 * - **It goes in steps**, not in every frame of the display. These movements are slow enough for it.
 * - **All the hands of a window step in the same frames.** On iOS a frame draws the whole window again, whatever
 *   changed in it, so two loops that wake apart would have it drawn twice. One loop wakes for the shortest step, and a
 *   hand with a longer one goes along with one of those.
 * - **Each window has a loop of its own.** Android can open a second one over the first, which then gets no frame
 *   until it is seen again: a loop for both could wait there, and what moves in the other would stand still.
 * - **It is read only while drawing**, so a step repaints the layer that reads it and composes nothing.
 *
 * A step is as long as the time that has passed, so a frame that comes late changes no pace.
 */
internal class LoopClock(
    private val time: TimeSource = TimeSource.Monotonic,
) {
    /** Those in which something moves, by the clock that hands out their frames. */
    private val windows = mutableMapOf<MonotonicFrameClock, Window>()

    /** Moves [hand] until cancelled, from where it stood: the time before this call does not count. */
    suspend fun run(hand: Hand) {
        val frames = checkNotNull(currentCoroutineContext()[MonotonicFrameClock])
        val window = windows.getOrPut(frames, ::Window)
        hand.start()
        window.running += hand
        try {
            window.lead.withLock {
                while (true) {
                    val frame =
                        frames.withFrameNanos { now ->
                            window.running.forEach { it.moveTo(now) }
                            time.markNow()
                        }
                    // Counted from the frame: from after its drawing, the wait would end too late for the next one.
                    delay(window.running.minOf { it.step } - frame.elapsedNow())
                }
            }
        } finally {
            window.running -= hand
            if (window.running.isEmpty()) windows -= frames
        }
    }

    private class Window {
        val running = mutableListOf<Hand>()

        /** Held by the hand whose coroutine drives them all; when that one stops, the next takes over. */
        val lead = Mutex()
    }

    /** The time of one movement. It moves on in the first frame that comes a [step] or more after the last. */
    class Hand(
        val step: Duration,
    ) {
        private val moved = mutableLongStateOf(0)
        private var last: Long? = null

        val seconds: Float get() = moved.longValue / NANOS_PER_SECOND

        fun start() {
            last = null
        }

        /** [now] is the time of the frame, in nanoseconds. The first one after a start only marks where it starts. */
        fun moveTo(now: Long) {
            val since = last
            if (since != null) {
                if (now - since < step.inWholeNanoseconds) return
                moved.longValue += now - since
            }
            last = now
        }
    }
}

/**
 * The seconds a movement has been [running]: it stops where it is and goes on from there. Read it only while drawing.
 */
@Composable
internal fun rememberLoopClock(
    running: Boolean,
    stepMillis: Long = LINE_STEP_MILLIS,
): () -> Float {
    val hand = remember(stepMillis) { LoopClock.Hand(stepMillis.milliseconds) }
    LaunchedEffect(running, hand) { if (running) appClock.run(hand) }
    return remember(hand) { { hand.seconds } }
}

/**
 * [rememberLoopClock] for bars that say something goes on; `null` where they stand still. Android can stretch or shorten
 * the time every animation takes, down to 0 for a reader who removed them, and these bars follow as Compose's own
 * animations do.
 */
@Composable
internal fun rememberIndicatorClock(): (() -> Float)? {
    val scale = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    val still = rememberReducedMotion() || scale == 0f
    val clock = rememberLoopClock(running = !still)
    return if (still) {
        null
    } else {
        { clock() / scale }
    }
}

/** One for the whole app: it tells the windows apart. */
private val appClock = LoopClock()

/**
 * The step of thin lines and bars, about thirty a second: their edges would show a coarser one. It is a little shorter
 * than the frames a step takes, two at 60 Hz and four at 120 Hz, since a wait as long as they are misses the last.
 */
internal const val LINE_STEP_MILLIS = 28L

/** The step of soft lights and clouds, which move by a pixel or two in it: every third of [LINE_STEP_MILLIS]. */
internal const val CLOUD_STEP_MILLIS = 95L

private const val NANOS_PER_SECOND = 1_000_000_000f
