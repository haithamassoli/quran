package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.testing.verticalFold
import com.haithamassoli.aywabayan.ui.testing.window
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HifzColumnsTest {
    @Test
    fun theColumnsStandAsFarFromTheFoldOnBothSides() {
        // Away from the middle, or with a navigation bar at one side: equal columns would cross either.
        for ((hinge, left, right) in listOf(Triple(34, 16, 16), Triple(34, 64, 16), Triple(0, 16, 64))) {
            val columns = hifzColumns(window(960, 700, verticalFold(440, 700, hinge = hinge)), left.dp, right.dp)
            val share = (960 - left - right - columns.gap.value) / (columns.first + columns.second)
            val before = 440 - (left + columns.second * share)
            val after = 960 - right - columns.first * share - (440 + hinge)
            assertTrue(before > 0, "hinge $hinge, insets $left and $right: $before")
            assertEquals(before, after, absoluteTolerance = 0.01f, "hinge $hinge, insets $left and $right")
        }
    }

    @Test
    fun theColumnsOfAFlatWindowAreEqual() {
        assertEquals(HifzColumns(), hifzColumns(window(1180, 820), left = 16.dp, right = 16.dp))
        assertEquals(HifzColumns(), hifzColumns(window(874, 402), left = 62.dp, right = 16.dp))
    }
}
