package com.haithamassoli.aywabayan.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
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

    // TraceSectionMetric is experimental API. The section is Compose's own text layout, here mostly the preview
    // card's: its surah line's auto-size used to lay the line out once per candidate size (SurahLineAutoSize).
    @OptIn(ExperimentalMetricApi::class)
    @Test
    fun scrub() =
        rule.measureRepeated(
            packageName = PACKAGE,
            metrics =
                listOf(
                    FrameTimingMetric(),
                    TraceSectionMetric("TextAnnotatedStringNode:measure", TraceSectionMetric.Mode.Sum),
                ),
            compilationMode = CompilationMode.Full(),
            iterations = benchmarkIterations,
            setupBlock = {
                restartReader()
                device.setTafsirMode(on = false)
                device.goToPage(START_PAGE)
                device.openPageSlider()
            },
        ) {
            // Page 1 is at the right end: right to left goes to the end of the mushaf, then back, then halfway.
            for ((from, to) in listOf(TRACK_END to TRACK_START, TRACK_START to TRACK_END, TRACK_END to TRACK_MIDDLE)) {
                device.scrubSlider(from, to)
            }
        }

    private companion object {
        // Inside the track's insets, and away from the screen edges, where a swipe is the system's back gesture.
        const val TRACK_START = 0.2f
        const val TRACK_MIDDLE = 0.5f
        const val TRACK_END = 0.8f
    }
}
