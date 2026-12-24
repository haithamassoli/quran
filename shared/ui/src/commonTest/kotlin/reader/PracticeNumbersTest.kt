package com.haithamassoli.aywabayan.ui.reader

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PracticeNumbersTest {
    @Test
    fun numbersAcceptArabicDigitsAndRespectTheirMaximum() {
        assertEquals(604, practiceNumber("٦٠٤", 604))
        assertEquals(13, practiceNumber(" 13 ", 604))
        assertEquals(99, practiceNumber("۹۹", 604))
        for (invalid in listOf("", "٠", "٦٠٥", "-1", "1234", "١a")) assertNull(practiceNumber(invalid, 604))
    }
}
