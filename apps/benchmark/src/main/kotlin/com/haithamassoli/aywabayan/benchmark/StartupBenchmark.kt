package com.haithamassoli.aywabayan.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold start to the reader's first page: time to initial display, and time to full display, which the app
 * reports once the page has its line images, ornaments and marker numbers (ReportFullyDrawnWhen in shared/ui).
 * Without compilation (the worst case, a fresh install before the runtime compiles anything) and with the app's
 * baseline profile (BaselineProfileGenerator), as an install from the store compiles it.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun coldNoCompilation() = cold(CompilationMode.None())

    @Test
    fun coldBaselineProfile() = cold(CompilationMode.Partial(BaselineProfileMode.UseIfAvailable))

    // TraceSectionMetric is experimental API; the section name is the app's own (traceSection in shared/ui).
    @OptIn(ExperimentalMetricApi::class)
    private fun cold(compilationMode: CompilationMode) {
        var prepared = false
        rule.measureRepeated(
            packageName = PACKAGE,
            metrics = listOf(StartupTimingMetric(), TraceSectionMetric("decodePage", TraceSectionMetric.Mode.Sum)),
            compilationMode = compilationMode,
            startupMode = StartupMode.COLD,
            iterations = iterations(default = 10),
            setupBlock = {
                if (!prepared) {
                    // Once: the first launch after an install copies the databases, which is not what is measured,
                    // and every start opens the same page of the mushaf mode.
                    launchReader()
                    device.setTafsirMode(on = false)
                    device.goToPage(START_PAGE)
                    killProcess()
                    prepared = true
                }
                pressHome()
            },
        ) {
            startActivityAndWait()
            // Time to full display comes later than the first frame: wait for the bars the reader shows with its
            // first page, then for them to hide a second later, by when the page has long been drawn.
            device.wait(Until.hasObject(By.desc(INDEX)), STARTUP_TIMEOUT_MS)
            device.wait(Until.gone(By.desc(INDEX)), STARTUP_TIMEOUT_MS)
        }
    }

    private companion object {
        const val STARTUP_TIMEOUT_MS = 10_000L
    }
}
