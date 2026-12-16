package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.Fold
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Where the tafsir mode puts its list and its page in the windows the reader is laid out for, in dp. */
class TafsirLayoutTest {
    private fun window(
        width: Int,
        height: Int,
        fold: Fold? = null,
    ) = WindowShape(DpSize(width.dp, height.dp), fold)

    private fun verticalFold(
        at: Int,
        height: Int,
        hinge: Int = 0,
    ) = Fold(DpRect(at.dp, 0.dp, (at + hinge).dp, height.dp), vertical = true, halfOpen = false)

    private fun horizontalFold(
        at: Int,
        width: Int,
        halfOpen: Boolean,
    ) = Fold(DpRect(0.dp, at.dp, width.dp, at.dp), vertical = false, halfOpen = halfOpen)

    /** What a rail takes at an edge without a system bar or a cutout there: [railRoom] of no inset. */
    private val rail = railRoom(0.dp)

    private fun beside(shape: WindowShape) = tafsirBesidePage(shape, leftRoom = rail, rightRoom = rail)

    @Test
    fun theTafsirFillsTheWindowWhereTheMushafShowsOnePage() {
        assertNull(beside(window(402, 874)), "phone held upright")
        assertNull(beside(window(874, 402)), "phone held sideways: too low for a page beside the tafsir")
        assertNull(beside(window(466, 678)), "iPhone Duo cover screen")
        assertNull(beside(window(669, 951, horizontalFold(475, 669, halfOpen = true))), "tabletop")
        assertNull(beside(window(669, 951, horizontalFold(475, 669, halfOpen = false))), "Duo open sideways, flat")
        assertNull(beside(window(820, 1180)), "tablet held upright")
    }

    @Test
    fun onAnOpenDuoThePageTakesTheRightHalfAndTheTafsirTheLeft() {
        val layout = assertNotNull(beside(window(951, 669, verticalFold(475, 669))))
        // The tafsir runs from the left rail to a gap before the fold.
        assertEquals(rail, layout.tafsirLeft)
        assertEquals(475.dp - TafsirSpineGap, layout.tafsirRight)
        // The page keeps the spread's gutter from the fold and gives up a few dp to stand beside the right rail.
        assertEquals(475.dp + SpreadGutter, layout.pageLeft)
        assertNear(951.dp - rail, layout.pageLeft + layout.pageWidth)
        assertTrue(layout.pageWidth <= 669.dp * SPREAD_PAGE_RATIO)
    }

    @Test
    fun nothingRunsUnderAHinge() {
        val layout = assertNotNull(beside(window(960, 700, verticalFold(470, 700, hinge = 20))))
        assertTrue(layout.tafsirRight < 470.dp)
        assertTrue(layout.pageLeft >= 490.dp + SpreadGutter)
    }

    @Test
    fun onAnOpenPixelFoldThePageStandsBesideTheRailNeverUnderIt() {
        val layout = assertNotNull(beside(window(852, 883, verticalFold(426, 883))))
        assertEquals(426.dp - TafsirSpineGap, layout.tafsirRight)
        assertEquals(426.dp + SpreadGutter, layout.pageLeft)
        // The rails stay in the tafsir mode, so the page gives up their room rather than lose words under one.
        assertEquals(852.dp - rail, layout.pageLeft + layout.pageWidth)
    }

    @Test
    fun thePageKeepsClearOfWhatTheSystemHoldsAtTheRightEdge() {
        val inset = 86.dp
        val layout =
            assertNotNull(
                tafsirBesidePage(
                    window(951, 669, verticalFold(475, 669)),
                    leftRoom = rail,
                    rightRoom = railRoom(inset),
                    rightInset = inset,
                ),
            )
        assertTrue(layout.pageLeft + layout.pageWidth <= 951.dp - railRoom(inset))
    }

    @Test
    fun onATabletSidewaysThePageIsCentredBetweenTheSpineAndTheRail() {
        val layout = assertNotNull(beside(window(1180, 820)))
        assertEquals(590.dp - TafsirSpineGap, layout.tafsirRight)
        assertNear(820.dp * SPREAD_PAGE_RATIO, layout.pageWidth)
        val start = 590.dp + SpreadGutter
        val end = 1180.dp - rail
        assertNear(layout.pageLeft - start, end - (layout.pageLeft + layout.pageWidth))
    }

    @Test
    fun theListKeepsRoomOnlyForTheBarsThatAreThere() {
        val status = 54.dp
        val navigation = 34.dp
        val bars = tafsirListRoom(ReaderChrome.BARS, status, navigation)
        assertEquals(status + BarHeight, bars.top)
        assertTrue(bars.bottom > navigation + BarHeight)
        listOf(ReaderChrome.RAILS, ReaderChrome.COVER_RAILS).forEach { chrome ->
            val rails = tafsirListRoom(chrome, status, navigation)
            assertTrue(rails.top in status..<status + BarHeight, "$chrome: no top bar to keep room for")
            assertTrue(rails.bottom in navigation..<navigation + BarHeight, "$chrome: no toolbar at the foot")
        }
        // The list ends at the fold; the navigation bar is below it, under the toolbar.
        val tabletop = tafsirListRoom(ReaderChrome.TABLETOP, status, navigation)
        assertTrue(tabletop.top < status + BarHeight)
        assertTrue(tabletop.bottom < navigation)
    }

    @Test
    fun thePagerTheReaderTurnedLeadsTheOther() {
        assertNull(stepMove(inStep = 10, page = 10, tafsir = 10))
        assertEquals(StepMove(tafsirFollows = true, to = 11), stepMove(inStep = 10, page = 11, tafsir = 10))
        assertEquals(StepMove(tafsirFollows = false, to = 9), stepMove(inStep = 10, page = 10, tafsir = 9))
        // An index jump moves the page while the tafsir was being dragged: the page wins.
        assertEquals(StepMove(tafsirFollows = true, to = 300), stepMove(inStep = 10, page = 300, tafsir = 11))
        // Both landed on the same page: nothing to do.
        assertNull(stepMove(inStep = 10, page = 11, tafsir = 11))
    }

    private fun assertNear(
        expected: Dp,
        actual: Dp,
    ) = assertTrue(kotlin.math.abs((expected - actual).value) < 0.5f, "expected $expected, was $actual")
}
