package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.Fold
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The drawer fills the right pane of a window of two panes, and keeps Ayah's width everywhere else. */
class IndexDrawerHostTest {
    private fun window(
        width: Int,
        height: Int,
        fold: Fold? = null,
    ) = WindowShape(DpSize(width.dp, height.dp), fold)

    private fun verticalFold(
        left: Int,
        right: Int,
        height: Int,
    ) = Fold(DpRect(left.dp, 0.dp, right.dp, height.dp), vertical = true, halfOpen = false)

    private fun width(shape: WindowShape) = indexDrawerWidth(shape, shape.size.width)

    @Test
    fun aPhoneHeldUprightKeepsAyahsDrawer() {
        assertEquals(370.dp, width(window(402, 874)))
        assertEquals(0.6f, indexDrawerScrim(window(402, 874)).alpha)
    }

    @Test
    fun oneWidePaneCapsTheDrawerAtFiveHundred() {
        // The iPhone Duo's cover screen, the Duo's inner screen turned, a tablet held upright.
        assertEquals(434.dp, width(window(466, 678)))
        assertEquals(500.dp, width(window(669, 951)))
        assertEquals(500.dp, width(window(834, 1194)))
    }

    @Test
    fun theOpenIphoneDuoGetsTheRightHalfUpToItsFold() {
        assertEquals(476.dp, width(window(951, 669, verticalFold(475, 475, 669))))
    }

    @Test
    fun aHingeKeepsTheDrawerOnItsRightSide() {
        assertEquals(470.dp, width(window(951, 669, verticalFold(470, 481, 669))))
    }

    @Test
    fun theOpenPixelFoldGetsItsRightHalf() {
        assertEquals(395.dp, width(window(790, 820, verticalFold(395, 395, 820))))
    }

    @Test
    fun aWideWindowWithoutAFoldSplitsInTheMiddle() {
        assertEquals(437.dp, width(window(874, 402)))
        assertEquals(683.dp, width(window(1366, 1024)))
    }

    @Test
    fun thePageBesideTheDrawerStaysReadable() {
        val open = window(951, 669, verticalFold(475, 475, 669))
        assertTrue(indexDrawerScrim(open).alpha < 0.2f)
        assertTrue(indexDrawerScrim(window(874, 402)).alpha < 0.2f)
    }
}
