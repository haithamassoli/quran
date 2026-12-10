package com.haithamassoli.aywabayan.ui.study.tafsir

import kotlin.test.Test
import kotlin.test.assertEquals

internal class FileSizeTest {
    @Test
    fun sizesUnderAMegabyteAreInWholeKilobytes() {
        assertEquals(FileSize("952", FileSize.SizeUnit.KB), fileSize(974_848))
    }

    @Test
    fun sizesUnderTenMegabytesKeepOneTruncatedDecimal() {
        assertEquals(FileSize("1.0", FileSize.SizeUnit.MB), fileSize(1_048_576))
        assertEquals(FileSize("1.1", FileSize.SizeUnit.MB), fileSize(1_220_608))
        assertEquals(FileSize("9.9", FileSize.SizeUnit.MB), fileSize(10_485_759))
    }

    @Test
    fun sizesFromTenMegabytesAreInWholeMegabytes() {
        assertEquals(FileSize("10", FileSize.SizeUnit.MB), fileSize(10_485_760))
        assertEquals(FileSize("44", FileSize.SizeUnit.MB), fileSize(46_764_032))
    }
}
