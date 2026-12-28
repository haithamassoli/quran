package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.testing.verticalFold
import com.haithamassoli.aywabayan.ui.testing.window
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReadingWidthTest {
    @Test
    fun aColumnStandsInTheMiddleOfAWideWindowAndFillsANarrowOne() {
        assertEquals(368.dp, sideRoom(1376.dp))
        assertEquals(0.dp, sideRoom(640.dp))
        assertEquals(0.dp, sideRoom(402.dp))
        assertEquals(116.dp, sideRoom(1032.dp, widest = 800.dp))
    }

    @Test
    fun aTabletHasLargerTextWhicheverWayItIsHeldAndAPhoneDoesNot() {
        listOf(window(744, 1133), window(1133, 744), window(1376, 1032)).forEach {
            assertTrue(textBase(it) > 1f, "$it")
        }
        listOf(
            window(402, 874),
            window(874, 402),
            window(951, 669, verticalFold(475, 669)),
            window(500, 1032),
        ).forEach {
            assertEquals(1f, textBase(it), "$it")
        }
    }
}
