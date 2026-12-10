package com.haithamassoli.aywabayan.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The search: flinging the thousands of results of «من» (ayahs with their highlighted Quran text). */
@RunWith(AndroidJUnit4::class)
class SearchBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun flingResults() =
        rule.measureRepeated(
            packageName = PACKAGE,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.Full(),
            iterations = iterations(default = 10),
            setupBlock = {
                restartReader()
                device.setTafsirMode(on = false)
                device.search(QUERY, resultText = AYAHS_SECTION)
            },
        ) {
            device.flingScreen(times = FLINGS)
        }

    private companion object {
        const val QUERY = "من"

        /** The header of the ayah results, «الآيات (…)» (strings_search.xml). */
        const val AYAHS_SECTION = "الآيات"
        const val FLINGS = 5
    }
}
