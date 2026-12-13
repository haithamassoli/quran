package com.haithamassoli.aywabayan.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MemoryUsageMetric
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Turning mushaf pages as fast as a reader can: 20 flings from page 300 without waiting for the pager to settle,
 * so a fling that lands while the pager still moves adds to it (about ten pages turn). Frame times, plus what the
 * app spends decoding line images (one `decodePage` section per line) and laying out the page texts (the trace
 * sections of shared/ui), and the peak memory.
 *
 * Fully compiled ([CompilationMode.Full]), as in all the jank tests: this compares code, not the JIT.
 */
@RunWith(AndroidJUnit4::class)
class PagerBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun fastFling() = measurePages(vertical = false)

    @Test
    fun continuousScroll() = measurePages(vertical = true)

    // TraceSectionMetric and MemoryUsageMetric are experimental API.
    @OptIn(ExperimentalMetricApi::class)
    private fun measurePages(vertical: Boolean) =
        rule.measureRepeated(
            packageName = PACKAGE,
            metrics =
                listOf(FrameTimingMetric(), MemoryUsageMetric(MemoryUsageMetric.Mode.Max)) +
                    // Mode.Sum reports the count of sections too (<name>SumMs and <name>Count).
                    listOf("decodePage", "layoutPageTexts", "rasterInk").map { section ->
                        TraceSectionMetric(section, TraceSectionMetric.Mode.Sum)
                    },
            compilationMode = CompilationMode.Full(),
            iterations = iterations(default = 10),
            setupBlock = {
                restartReader()
                device.setTafsirMode(on = false)
                // Reset any partial offset from the preceding fling before jumping to the starting page.
                device.setVerticalScroll(false)
                device.goToPage(START_PAGE)
                if (vertical) device.setVerticalScroll(true)
                device.hideBars()
            },
        ) {
            if (vertical) {
                device.flingScreen(times = SWIPES / 2)
            } else {
                device.swipeToNextPages(SWIPES)
                device.waitForIdle()
            }
        }

    // Each run can inherit the layout saved by an earlier run. Set it outside the measured frames.
    private fun UiDevice.setVerticalScroll(enabled: Boolean) {
        showBars()
        find(By.desc("الإعدادات")).click()
        val row = find(By.checkable(true).hasDescendant(By.text("التمرير العمودي")))
        if (row.isChecked != enabled) row.click()
        waitForIdle()
        pressBack()
        find(By.desc(INDEX))
        waitForIdle()
    }

    private companion object {
        const val SWIPES = 20
    }
}
