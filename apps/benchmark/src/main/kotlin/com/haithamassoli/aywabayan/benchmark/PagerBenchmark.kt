package com.haithamassoli.aywabayan.benchmark

import android.os.SystemClock
import android.view.Surface
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MemoryUsageMetric
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Turning mushaf pages as fast as a reader can: 20 flings from page 300 without waiting for the pager to settle,
 * so a fling that lands while the pager still moves adds to it (about ten pages turn). Frame times, plus what the
 * app spends decoding line images (one `decodePage` section per line) and laying out the page texts (the trace
 * sections of shared/ui), and the peak memory.
 *
 * The same flings with the phone on its side: one wide page ([landscapeOnePage]), or two facing pages with their
 * labels beside them («صفحتان في الوضع الأفقي», [landscapeTwoPages]), which composes and decodes twice the pages
 * per turn. The preferences are set upright, where Settings and the search are laid out as everywhere else, and the
 * phone turns before the measured frames.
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

    @Test
    fun landscapeOnePage() = measurePages(vertical = false, sideways = Sideways.ONE_PAGE)

    @Test
    fun landscapeTwoPages() = measurePages(vertical = false, sideways = Sideways.TWO_PAGES)

    /** The device as it was found, whatever a sideways test left: upright, turning with the sensor again. */
    @After
    fun turnUpright() {
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).run {
            setOrientationNatural()
            unfreezeRotation()
        }
    }

    // TraceSectionMetric and MemoryUsageMetric are experimental API.
    @OptIn(ExperimentalMetricApi::class)
    private fun measurePages(
        vertical: Boolean,
        sideways: Sideways? = null,
    ) = rule.measureRepeated(
        packageName = PACKAGE,
        metrics =
            listOf(FrameTimingMetric(), MemoryUsageMetric(MemoryUsageMetric.Mode.Max)) +
                // Mode.Sum reports the count of sections too (<name>SumMs and <name>Count).
                listOf("decodePage", "stackLines", "layoutPageTexts", "rasterInk").map { section ->
                    TraceSectionMetric(section, TraceSectionMetric.Mode.Sum)
                },
        compilationMode = CompilationMode.Full(),
        iterations = benchmarkIterations,
        setupBlock = {
            device.awaitUpright()
            restartReader()
            device.setTafsirMode(on = false)
            // Reset any partial offset from the preceding fling before jumping to the starting page.
            device.setVerticalScroll(false)
            sideways?.let { device.setSwitch(TWO_PAGES_SIDEWAYS, it == Sideways.TWO_PAGES) }
            device.goToPage(START_PAGE)
            if (vertical) device.setVerticalScroll(true)
            if (sideways != null) {
                device.setOrientationLeft()
                device.waitForIdle()
                // The reader lays its pages out again and decodes the new pair outside the measured frames.
                SystemClock.sleep(AFTER_TURN_MS)
            }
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
    private fun UiDevice.setVerticalScroll(enabled: Boolean) = setSwitch("التمرير العمودي", enabled)

    private fun UiDevice.setSwitch(
        title: String,
        enabled: Boolean,
    ) {
        showBars()
        find(By.desc("الإعدادات")).click()
        val row = find(By.checkable(true).hasDescendant(By.text(title)))
        if (row.isChecked != enabled) row.click()
        waitForIdle()
        pressBack()
        find(By.desc(INDEX))
        waitForIdle()
    }

    /**
     * Upright before the reader opens: the turn that ends a sideways test takes a moment, and Settings opened while
     * it is still sideways lays its rows out another way.
     */
    private fun UiDevice.awaitUpright() {
        setOrientationNatural()
        val deadline = SystemClock.uptimeMillis() + AFTER_TURN_MS
        while (displayRotation != Surface.ROTATION_0 &&
            SystemClock.uptimeMillis() < deadline
        ) {
            SystemClock.sleep(POLL_MS)
        }
        waitForIdle()
    }

    private enum class Sideways { ONE_PAGE, TWO_PAGES }

    private companion object {
        const val SWIPES = 20
        const val TWO_PAGES_SIDEWAYS = "صفحتان في الوضع الأفقي"

        /** Longer than the rotation's animation and the decoding of the pair it opens on. */
        const val AFTER_TURN_MS = 2_000L
        const val POLL_MS = 50L
    }
}
