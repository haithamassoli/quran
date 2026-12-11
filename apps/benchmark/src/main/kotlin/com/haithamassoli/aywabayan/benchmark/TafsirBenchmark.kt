package com.haithamassoli.aywabayan.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The tafsir mode «وضع التفسير»: flinging the list of a page (its ayahs and the chosen tafsirs, the default
 * choice of a fresh install) and turning pages. The app remembers the mode, so the test turns it off again.
 */
@RunWith(AndroidJUnit4::class)
class TafsirBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun flingAndSwipe() =
        rule.measureRepeated(
            packageName = PACKAGE,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.Full(),
            iterations = iterations(default = 10),
            setupBlock = {
                restartReader()
                device.setTafsirMode(on = true)
                device.goToPage(START_PAGE)
            },
        ) {
            repeat(PAGES) {
                device.flingScreen(times = FLINGS)
                device.swipeToNextPages(1)
                device.waitForIdle()
            }
        }

    /** Leaves the app in the mushaf mode for the other tests and for whoever uses the device next. */
    @After
    fun turnTafsirModeOff() {
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        device.executeShellCommand("am start -W -n $PACKAGE/.MainActivity")
        device.setTafsirMode(on = false)
    }

    private companion object {
        const val PAGES = 3
        const val FLINGS = 2
    }
}
