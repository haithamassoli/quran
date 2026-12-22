package com.haithamassoli.aywabayan.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The first visit to the screens around the page after a cold start: the surah card, the display sheet, the
 * settings, the memorization and the listening mode ([visitScreens]). Compiled with the baseline profile only, as an
 * install from the store is, where the other tests compile the whole app: code the profile does not name is
 * interpreted here, and slower. The frame times are those of the whole visit; which screen or method the profile
 * lacks is to be looked up in the profile itself.
 */
@RunWith(AndroidJUnit4::class)
class ScreensBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun firstVisit() =
        rule.measureRepeated(
            packageName = PACKAGE,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
            iterations = benchmarkIterations,
            setupBlock = {
                restartReader()
                device.setTafsirMode(on = false)
                device.goToPage(START_PAGE)
            },
        ) {
            device.visitScreens()
        }
}
