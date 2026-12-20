package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.Fold
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Where the memorization puts its page and its controls in each window, in dp (points on iOS). */
class PracticeLayoutTest {
    private fun window(
        width: Int,
        height: Int,
        fold: Fold? = null,
    ) = WindowShape(DpSize(width.dp, height.dp), fold)

    private fun verticalFold(
        at: Int,
        height: Int,
        hinge: Int = 0,
        halfOpen: Boolean = false,
    ) = Fold(DpRect(at.dp, 0.dp, (at + hinge).dp, height.dp), vertical = true, halfOpen = halfOpen)

    private fun horizontalFold(
        at: Int,
        width: Int,
        halfOpen: Boolean,
    ) = Fold(DpRect(0.dp, at.dp, width.dp, at.dp), vertical = false, halfOpen = halfOpen)

    @Test
    fun phonesHeldUprightAndTheCoverScreenKeepTheRows() {
        listOf(
            window(402, 874) to "phone held upright",
            window(466, 678) to "iPhone Duo cover screen",
            window(820, 1180) to "tablet held upright",
            window(669, 951, horizontalFold(475, 669, halfOpen = false)) to "Duo upright, lying flat",
        ).forEach { (shape, name) -> assertEquals(PracticeLayout.Rows, practiceLayout(shape), name) }
    }

    @Test
    fun anOpenIphoneDuoHasThePanelLeftOfTheFoldAndThePageRightOfIt() {
        val panes = assertIs<PracticeLayout.Panes>(practiceLayout(window(951, 669, verticalFold(475, 669))))
        assertEquals(467.dp, panes.panelEnd)
        assertEquals(481.dp, panes.pageStart)
        assertEquals(16.dp..467.dp, panes.panel(leftInset = 0.dp))
        // The page stops at the step rail, which keeps 8 dp from the right edge.
        assertEquals(481.dp..883.dp, panes.page(windowWidth = 951.dp, rightInset = 0.dp))
        // Half open like a book, the same.
        assertEquals(panes, practiceLayout(window(951, 669, verticalFold(475, 669, halfOpen = true))))
    }

    @Test
    fun anOpenPixelFoldSplitsOnItsFoldThoughItIsTallerThanWide() {
        val panes = assertIs<PracticeLayout.Panes>(practiceLayout(window(852, 883, verticalFold(426, 883))))
        assertEquals(418.dp, panes.panelEnd)
        assertEquals(432.dp, panes.pageStart)
    }

    @Test
    fun nothingRunsUnderAHinge() {
        val panes = assertIs<PracticeLayout.Panes>(practiceLayout(window(960, 700, verticalFold(470, 700, hinge = 20))))
        assertTrue(panes.panel(0.dp).endInclusive < 470.dp)
        assertTrue(panes.page(960.dp, 0.dp).start > 490.dp)
    }

    @Test
    fun aTabletOnItsSideSplitsInTheMiddle() {
        val panes = assertIs<PracticeLayout.Panes>(practiceLayout(window(1180, 820)))
        assertEquals(582.dp, panes.panelEnd)
        assertEquals(596.dp, panes.pageStart)
        // A navigation bar or a cutout at the right edge moves the rail, and the page with it.
        assertEquals(596.dp..1068.dp, panes.page(1180.dp, rightInset = 44.dp))
        assertEquals(60.dp..582.dp, panes.panel(leftInset = 44.dp))
    }

    @Test
    fun aPhoneOnItsSideSplitsInTheMiddleWithTheCompactPanel() {
        // A Galaxy S23: the rows would leave the page about a sixth of the height.
        val panes = assertIs<PracticeLayout.Panes>(practiceLayout(window(780, 360)))
        assertTrue(panes.compact)
        assertEquals(382.dp, panes.panelEnd)
        assertEquals(396.dp, panes.pageStart)
        // The page keeps clear of the step rail and of a navigation bar or a cutout at the right edge.
        assertEquals(396.dp..712.dp, panes.page(780.dp, rightInset = 0.dp))
        // An iPhone on its side, which has a spine, and a wide but low window without a fold: the same.
        assertTrue(assertIs<PracticeLayout.Panes>(practiceLayout(window(874, 402))).compact)
        assertTrue(assertIs<PracticeLayout.Panes>(practiceLayout(window(1000, 460))).compact)
    }

    @Test
    fun aWindowTallEnoughForTheFullPanelIsNotCompact() {
        assertFalse(assertIs<PracticeLayout.Panes>(practiceLayout(window(1180, 820))).compact)
        assertFalse(assertIs<PracticeLayout.Panes>(practiceLayout(window(951, 669, verticalFold(475, 669)))).compact)
    }

    @Test
    fun theTabletopPoseHasThePageAboveTheFoldAndTheControlsBelowIt() {
        val tabletop =
            assertIs<PracticeLayout.Tabletop>(practiceLayout(window(669, 951, horizontalFold(475, 669, true))))
        assertEquals(469.dp, tabletop.pageEnd)
        assertEquals(481.dp, tabletop.controlsStart)
        // A wide window bent along its horizontal fold too, though it has a spine.
        assertIs<PracticeLayout.Tabletop>(practiceLayout(window(883, 852, horizontalFold(426, 883, true))))
    }

    @Test
    fun aPixelFoldOnItsSideLyingFlatSplitsAtItsMiddle() {
        val panes = assertIs<PracticeLayout.Panes>(practiceLayout(window(883, 852, horizontalFold(426, 883, false))))
        assertEquals(433.5.dp, panes.panelEnd)
    }
}
