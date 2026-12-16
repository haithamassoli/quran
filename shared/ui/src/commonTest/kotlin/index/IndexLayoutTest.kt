package com.haithamassoli.aywabayan.ui.index

import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.Fold
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Where the drawer's tabs go on each window, and where its rail starts. */
class IndexLayoutTest {
    private fun window(
        width: Int,
        height: Int,
        fold: Fold? = null,
    ) = WindowShape(DpSize(width.dp, height.dp), fold)

    @Test
    fun aPhoneHeldUprightKeepsItsTabsAtTheTop() {
        assertFalse(indexTabsAtSide(window(402, 874)))
    }

    @Test
    fun wideAndShortWindowsGetTheRail() {
        val windows =
            listOf(
                window(874, 402),
                window(466, 678),
                window(951, 669, Fold(DpRect(475.dp, 0.dp, 475.dp, 669.dp), vertical = true, halfOpen = false)),
                window(790, 820),
                window(1366, 1024),
                window(834, 1194),
            )
        windows.forEach { assertTrue(indexTabsAtSide(it), "$it") }
    }

    @Test
    fun theRailStaysUnderAHorizontalFold() {
        val turned = window(669, 951, Fold(DpRect(0.dp, 470.dp, 669.dp, 481.dp), vertical = false, halfOpen = true))
        assertEquals(481.dp, railTop(turned))
        assertEquals(0.dp, railTop(window(790, 820)))
    }

    @Test
    fun underAFoldTheRailDoesNotPadForTheStatusBarAgain() {
        val turned = window(669, 951, Fold(DpRect(0.dp, 470.dp, 669.dp, 481.dp), vertical = false, halfOpen = true))
        assertEquals(WindowInsetsSides.Right + WindowInsetsSides.Bottom, railSides(turned))
        assertEquals(WindowInsetsSides.Right + WindowInsetsSides.Vertical, railSides(window(790, 820)))
    }

    @Test
    fun onTwoPanesTheListsDoNotPadForABarAtTheLeftEdge() {
        assertEquals(WindowInsetsSides.Bottom, listSides(window(874, 402)))
        assertEquals(WindowInsetsSides.Bottom + WindowInsetsSides.Left, listSides(window(466, 678)))
    }
}
