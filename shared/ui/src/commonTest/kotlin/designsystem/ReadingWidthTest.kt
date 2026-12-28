package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class ReadingWidthTest {
    @Test
    fun aColumnStandsInTheMiddleOfAWideWindowAndFillsANarrowOne() {
        assertEquals(368.dp, sideRoom(1376.dp))
        assertEquals(0.dp, sideRoom(640.dp))
        assertEquals(0.dp, sideRoom(402.dp))
        assertEquals(116.dp, sideRoom(1032.dp, widest = 800.dp))
    }
}
