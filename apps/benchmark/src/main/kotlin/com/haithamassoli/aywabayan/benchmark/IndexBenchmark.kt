package com.haithamassoli.aywabayan.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The index drawer «الفهرس»: flinging the surah list down and up, then the same on the quarter list «الأرباع». */
@RunWith(AndroidJUnit4::class)
class IndexBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun flingLists() =
        rule.measureRepeated(
            packageName = PACKAGE,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.Full(),
            iterations = iterations(default = 10),
            setupBlock = {
                restartReader()
                device.setTafsirMode(on = false)
                device.goToPage(START_PAGE)
                device.openIndex()
            },
        ) {
            // Each list is found by its juz headers («الجزء الأول» ...), which both lists have wherever they are scrolled.
            device.flingList(inside = By.textStartsWith(JUZ_HEADER), times = FLINGS)
            device.find(By.text(QUARTERS)).click()
            device.flingList(inside = By.textStartsWith(JUZ_HEADER), times = FLINGS)
        }

    private companion object {
        const val FLINGS = 3
        const val JUZ_HEADER = "الجزء"
    }
}
