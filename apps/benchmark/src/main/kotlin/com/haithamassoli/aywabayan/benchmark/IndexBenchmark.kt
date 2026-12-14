package com.haithamassoli.aywabayan.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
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
            iterations = benchmarkIterations,
            setupBlock = {
                restartReader()
                device.setTafsirMode(on = false)
                device.goToPage(START_PAGE)
                device.openIndex()
            },
        ) {
            device.flingIndexLists(FLINGS)
        }

    private companion object {
        const val FLINGS = 3
    }
}
