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
        assertFalse(phone.sideways)
    }

    @Test
    fun onlyAWindowOnItsSideTooLowForStackedSectionsIsSideways() {
        // A Galaxy S23 and an iPhone 17 Pro Max on their side.
        assertTrue(window(780, 360).sideways)
        assertTrue(window(956, 440).sideways)
        // A tablet on its side has the height; a cover screen and a narrow split screen have not the width.
        assertFalse(window(1180, 820).sideways)
        assertFalse(window(466, 678).sideways)
        assertFalse(window(500, 320).sideways)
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
        assertEquals(WindowShape.Halves(475.dp, 475.dp), tabletop.halves)
        assertNull(tabletop.spine)
        val flat = window(669, 951, horizontalFold(475, 669, halfOpen = false))
        assertFalse(flat.tabletop)
        val hinge = Fold(DpRect(0.dp, 465.dp, 669.dp, 485.dp), vertical = false, halfOpen = true)
        assertEquals(WindowShape.Halves(465.dp, 485.dp), window(669, 951, hinge).halves, "a hinge band")
        assertNull(window(951, 669, verticalFold(475, 669)).halves, "a vertical fold")
    }

    @Test
    fun aFoldReportedForTheWindowBeforeAResizeDoesNotLieInIt() {
        val fold = horizontalFold(475, 669)
        assertTrue(fold.liesWithin(DpSize(669.dp, 951.dp)))
        assertFalse(fold.liesWithin(DpSize(669.dp, 400.dp)), "shorter than the fold is low")
        assertFalse(verticalFold(475, 669).liesWithin(DpSize(400.dp, 669.dp)), "narrower than the fold is far")
    }

    @Test
    fun twoPanesMeetOnTheFoldAndClearOfItsHinge() {
        assertNull(window(402, 874).panes, "phone held upright")
        assertNull(window(466, 678).panes, "iPhone Duo cover screen")
        assertNull(window(812, 375).panes, "small phone sideways")
        assertNull(window(820, 1180).panes, "tablet upright")
        assertNull(window(1032, 1376).panes, "large tablet upright")
        assertNull(window(669, 951, horizontalFold(475, 669)).panes, "tabletop")
        assertEquals(WindowShape.Panes(475.dp, 475.dp, onFold = true), window(951, 669, verticalFold(475, 669)).panes)
        assertEquals(WindowShape.Panes(395.dp, 395.dp, onFold = true), window(790, 820, verticalFold(395, 820)).panes)
        val hinge = Fold(DpRect(470.dp, 0.dp, 490.dp, 700.dp), vertical = true, halfOpen = false)
        assertEquals(WindowShape.Panes(470.dp, 490.dp, onFold = true), window(960, 700, hinge).panes)
        assertEquals(WindowShape.Panes(590.dp, 590.dp, onFold = false), window(1180, 820).panes, "tablet sideways")
        assertEquals(WindowShape.Panes(437.dp, 437.dp, onFold = false), window(874, 402).panes, "large phone sideways")
    }
}
