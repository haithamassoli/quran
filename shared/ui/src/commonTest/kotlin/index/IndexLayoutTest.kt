package com.haithamassoli.aywabayan.ui.index

import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.testing.horizontalFold
import com.haithamassoli.aywabayan.ui.testing.verticalFold
import com.haithamassoli.aywabayan.ui.testing.window
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Where the drawer's tabs go on each window, and where its rail starts. */
class IndexLayoutTest {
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
                window(951, 669, verticalFold(475, 669)),
                window(790, 820),
                window(1366, 1024),
                window(834, 1194),
            )
        windows.forEach { assertTrue(indexTabsAtSide(it), "$it") }
    }

    @Test
    fun theRailStaysUnderAHorizontalFold() {
        val turned = window(669, 951, horizontalFold(470, 669, hinge = 11))
        assertEquals(481.dp, railTop(turned))
        assertEquals(0.dp, railTop(window(790, 820)))
    }

    @Test
    fun underAFoldTheRailDoesNotPadForTheStatusBarAgain() {
        val turned = window(669, 951, horizontalFold(470, 669, hinge = 11))
        assertEquals(WindowInsetsSides.Right + WindowInsetsSides.Bottom, railSides(turned))
        assertEquals(WindowInsetsSides.Right + WindowInsetsSides.Vertical, railSides(window(790, 820)))
    }

    @Test
    fun onTwoPanesTheListsDoNotPadForABarAtTheLeftEdge() {
        assertEquals(WindowInsetsSides.Bottom, listSides(window(874, 402)))
        assertEquals(WindowInsetsSides.Bottom + WindowInsetsSides.Left, listSides(window(466, 678)))
    }
}
