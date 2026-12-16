package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WindowShapeTest {
    private fun window(
        width: Int,
        height: Int,
        fold: Fold? = null,
    ) = WindowShape(DpSize(width.dp, height.dp), fold)

    private fun verticalFold(
        at: Int,
        height: Int,
        halfOpen: Boolean = false,
    ) = Fold(DpRect(at.dp, 0.dp, at.dp, height.dp), vertical = true, halfOpen = halfOpen)

    private fun horizontalFold(
        at: Int,
        width: Int,
        halfOpen: Boolean = true,
    ) = Fold(DpRect(0.dp, at.dp, width.dp, at.dp), vertical = false, halfOpen = halfOpen)

    @Test
    fun aPhoneHeldUprightKeepsItsBarsAcrossOnePane() {
        val phone = window(402, 874)
        assertEquals(WindowShape.WidthClass.COMPACT, phone.widthClass)
        assertFalse(phone.sideBars)
        assertNull(phone.spine)
        assertFalse(phone.tabletop)
    }

    @Test
    fun theCoverScreenOfAFoldingPhoneIsShortEnoughForSideBars() {
        // iPhone Duo's cover screen in points.
        val cover = window(466, 678)
        assertEquals(WindowShape.WidthClass.COMPACT, cover.widthClass)
        assertTrue(cover.sideBars)
        assertNull(cover.spine)
    }

    @Test
    fun aPhoneOnItsSideHasSideBarsButOnePane() {
        val sideways = window(874, 402)
        assertTrue(sideways.sideBars)
        // Expanded and wider than high, so it would hold two panes: the reader still checks a page fits in each.
        assertEquals(437.dp, sideways.spine)
    }

    @Test
    fun theOpenIphoneDuoSplitsAtItsFold() {
        val open = window(951, 669, verticalFold(475, 669))
        assertEquals(WindowShape.WidthClass.EXPANDED, open.widthClass)
        assertTrue(open.sideBars)
        assertEquals(475.dp, open.spine)
        assertFalse(open.tabletop)
    }

    @Test
    fun anOpenAndroidFoldableSplitsAtItsFoldThoughItIsTallerThanWide() {
        val open = window(780, 840, verticalFold(390, 840))
        assertEquals(WindowShape.WidthClass.MEDIUM, open.widthClass)
        assertEquals(390.dp, open.spine)
        assertTrue(open.twoPanes)
    }

    @Test
    fun aFoldNearTheEdgeIsNotASpine() {
        // A window that only overlaps the fold at its edge, such as one side of a split screen.
        val narrow = window(700, 840, verticalFold(650, 840))
        assertNull(narrow.spine)
    }

    @Test
    fun aTabletUprightHoldsOnePaneAndATabletSidewaysTwo() {
        assertNull(window(820, 1180).spine)
        assertEquals(590.dp, window(1180, 820).spine)
    }

    @Test
    fun aScreenBentAlongAHorizontalFoldIsOnATable() {
        val tabletop = window(669, 951, horizontalFold(475, 669))
        assertTrue(tabletop.tabletop)
        assertEquals(475.dp, tabletop.horizontalFold)
        assertNull(tabletop.spine)
        val flat = window(669, 951, horizontalFold(475, 669, halfOpen = false))
        assertFalse(flat.tabletop)
    }
}
