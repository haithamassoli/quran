package com.haithamassoli.aywabayan.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Scrubbing the page slider «الانتقال إلى صفحة» across the mushaf and lifting the finger, which opens the page
 * under it: the preview card while dragging, then a jump to a page that is not decoded yet.
 */
@RunWith(AndroidJUnit4::class)
class SliderBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun scrub() =
        rule.measureRepeated(
            packageName = PACKAGE,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.Full(),
            iterations = iterations(default = 10),
            setupBlock = {
                restartReader()
                device.setTafsirMode(on = false)
                device.goToPage(START_PAGE)
            },
        ) {
            // Page 1 is at the right end: right to left goes to the end of the mushaf, then back, then halfway.
            for ((from, to) in listOf(TRACK_END to TRACK_START, TRACK_START to TRACK_END, TRACK_END to TRACK_MIDDLE)) {
                device.showBars()
                val track = device.find(By.desc(PAGE_SLIDER)).visibleBounds
                val y = track.centerY()

                fun x(fraction: Float) = track.left + (track.width() * fraction).toInt()
                device.swipe(x(from), y, x(to), y, SCRUB_STEPS)
                device.waitForIdle()
            }
        }

    private companion object {
        // Inside the track's insets, and away from the screen edges, where a swipe is the system's back gesture.
        const val TRACK_START = 0.2f
        const val TRACK_MIDDLE = 0.5f
        const val TRACK_END = 0.8f

        /** About 5 ms a step: a scrub of 300 ms, slow enough for the preview card to follow. */
        const val SCRUB_STEPS = 60
    }
}
