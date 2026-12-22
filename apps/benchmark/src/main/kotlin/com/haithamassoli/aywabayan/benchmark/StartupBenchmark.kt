package com.haithamassoli.aywabayan.benchmark

import android.os.SystemClock
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.MemoryUsageMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold start to the reader's first page: time to initial display, and time to full display, which the app
 * reports once the page has its line images, ornaments and marker numbers (ReportFullyDrawnWhen in shared/ui).
 * Without compilation (the worst case, a fresh install before the runtime compiles anything) and with the app's
 * baseline profile (BaselineProfileGenerator), as an install from the store compiles it.
 *
 * And the cold start of an app closed on the listening screen, which opens on it again ([coldIntoListening]): the
 * mushaf page under it is not on screen, so nothing of it should decode, nor take memory.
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
            iterations = benchmarkIterations,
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

    // TraceSectionMetric and MemoryUsageMetric are experimental API.
    @OptIn(ExperimentalMetricApi::class)
    @Test
    fun coldIntoListening() {
        var prepared = false
        rule.measureRepeated(
            packageName = PACKAGE,
            metrics =
                listOf(
                    StartupTimingMetric(),
                    TraceSectionMetric("decodePage", TraceSectionMetric.Mode.Sum),
                    MemoryUsageMetric(MemoryUsageMetric.Mode.Last),
                ),
            compilationMode = CompilationMode.Partial(BaselineProfileMode.UseIfAvailable),
            startupMode = StartupMode.COLD,
            iterations = benchmarkIterations,
            setupBlock = {
                if (!prepared) {
                    launchReader()
                    device.setTafsirMode(on = false)
                    device.goToPage(START_PAGE)
                    device.openListening()
                    killProcess()
                    prepared = true
                }
                pressHome()
            },
        ) {
            startActivityAndWait()
            device.find(LISTENING_SCREEN, STARTUP_TIMEOUT_MS)
            // By now the reader under it would have decoded its page, were it asked to.
            SystemClock.sleep(SETTLE_MS)
        }
    }

    /** The next start opens on the reader again, for the other tests and whoever uses the device next. */
    @After
    fun leaveListening() {
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        device.executeShellCommand("am start -W -n $ACTIVITY")
        if (device.wait(Until.hasObject(LISTENING_SCREEN), UI_TIMEOUT_MS)) device.closeListening()
    }

    private companion object {
        const val STARTUP_TIMEOUT_MS = 10_000L
        const val SETTLE_MS = 2_000L
    }
}
