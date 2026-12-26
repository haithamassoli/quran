package com.haithamassoli.aywabayan.ui.downloads

import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.downloads_size_gb
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_size_kb
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_size_mb
import kotlin.test.Test
import kotlin.test.assertEquals

internal class FileSizeTest {
    private val kilobytes = Res.string.study_tafsir_manager_size_kb
    private val megabytes = Res.string.study_tafsir_manager_size_mb
    private val gigabytes = Res.string.downloads_size_gb

    @Test
    fun sizesUnderAMegabyteAreInWholeKilobytes() {
        assertEquals("952" to kilobytes, fileSize(974_848))
    }

    @Test
    fun sizesUnderTenMegabytesKeepOneTruncatedDecimal() {
        assertEquals("1.0" to megabytes, fileSize(1_048_576))
        assertEquals("1.1" to megabytes, fileSize(1_220_608))
        assertEquals("9.9" to megabytes, fileSize(10_485_759))
    }

    @Test
    fun sizesFromTenMegabytesAreInWholeMegabytes() {
        assertEquals("10" to megabytes, fileSize(10_485_760))
        assertEquals("44" to megabytes, fileSize(46_764_032))
        assertEquals("1023" to megabytes, fileSize(1_073_741_823))
    }

    @Test
    fun wholeGigabytesHaveNoDecimal() {
        assertEquals("1" to gigabytes, fileSize(1_073_741_824))
        assertEquals("1.5" to gigabytes, fileSize(1_610_612_736))
    }
}
