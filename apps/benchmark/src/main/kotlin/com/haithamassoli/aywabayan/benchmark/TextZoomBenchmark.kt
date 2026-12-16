package com.haithamassoli.aywabayan.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The pages of text, «المصحف النصي» and «وضع التفسير»: flinging and turning the text mushaf's pages, and pinching
 * the text of both larger and back. A pinch draws a scaled preview between the sizes and lays the text out again
 * at each size it crosses, so its frames show what a reader feels under the fingers. Each pinch out is followed by
 * a pinch in of the same span, which brings the size back near where the iteration started.
 */
@RunWith(AndroidJUnit4::class)
class TextZoomBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun textMushafFlingAndSwipe() =
        rule.measureRepeated(
            packageName = PACKAGE,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.Full(),
            iterations = benchmarkIterations,
            setupBlock = { openTextPages(TEXT_MODE) },
        ) {
            repeat(PAGES) {
                device.flingScreen(times = FLINGS)
                device.swipeToNextPages(1)
                device.waitForIdle()
            }
        }

    @Test
    fun textMushafPinch() = pinch(TEXT_MODE)

    @Test
    fun tafsirPinch() = pinch(TAFSIR_MODE)

    private fun pinch(mode: String) =
        rule.measureRepeated(
            packageName = PACKAGE,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.Full(),
            iterations = benchmarkIterations,
            setupBlock = { openTextPages(mode) },
        ) {
            device.pinchText(times = PINCHES)
        }

    private fun MacrobenchmarkScope.openTextPages(mode: String) {
        restartReader()
        device.setMode(mode)
        device.goToPage(START_PAGE)
    }

    /** Leaves the app in the mushaf mode, its text at 100 %, for the other tests and whoever uses the device next. */
    @After
    fun backToTheMushaf() {
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        device.executeShellCommand("am start -W -n $ACTIVITY")
        // A pinch leaves the text at some other size, which the other tests would measure.
        for (mode in listOf(TEXT_MODE, TAFSIR_MODE)) {
            device.setMode(mode)
            device.resetTextSize()
        }
        device.setMode(READING_MODE)
    }

    private companion object {
        const val PAGES = 3
        const val FLINGS = 2
        const val PINCHES = 3
    }
}
