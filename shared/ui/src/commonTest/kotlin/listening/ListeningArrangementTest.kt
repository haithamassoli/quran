package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.Fold
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The listening mode's layout on each window it is drawn for, in dp (points on iOS). */
class ListeningArrangementTest {
    /** The arrangement of a [width] × [height] window, its content inset by [left], [top], [right] and [bottom]. */
    private fun arrange(
        width: Int,
        height: Int,
        fold: Fold? = null,
        left: Int = 0,
        top: Int = 0,
        right: Int = 0,
        bottom: Int = 0,
    ) = listeningArrangement(
        WindowShape(DpSize(width.dp, height.dp), fold),
        DpRect(left.dp, top.dp, (width - right).dp, (height - bottom).dp),
    )

    private fun verticalFold(
        at: Int,
        height: Int,
        halfOpen: Boolean = false,
        hinge: Int = 0,
    ) = Fold(DpRect((at - hinge / 2).dp, 0.dp, (at + hinge / 2).dp, height.dp), vertical = true, halfOpen = halfOpen)

    private fun horizontalFold(
        at: Int,
        width: Int,
        halfOpen: Boolean = true,
    ) = Fold(DpRect(0.dp, at.dp, width.dp, at.dp), vertical = false, halfOpen = halfOpen)

    @Test
    fun aPhoneHeldUprightKeepsItsOneColumnWithTheDial() {
        assertEquals(ListeningArrangement.Single(dial = true), arrange(402, 874, top = 70, bottom = 42))
    }

    @Test
    fun aPhoneOnItsSideKeepsTheAyahBesideTheControlsThoughItsWindowHasASpine() {
        assertEquals(ListeningArrangement.Sideways, arrange(874, 402, left = 62, right = 62, bottom = 29))
    }

    @Test
    fun halfOfASplitScreenGivesTheDialUpForTheAyah() {
        assertEquals(ListeningArrangement.Single(dial = false), arrange(500, 420))
        assertEquals(ListeningArrangement.Single(dial = true), arrange(590, 820))
    }

    @Test
    fun aShortPhoneGivesTheDialUpForTheAyah() {
        assertEquals(ListeningArrangement.Single(dial = false), arrange(320, 568, top = 24, bottom = 24))
    }

    @Test
    fun theCoverScreenOfAFoldingPhoneIsOneColumn() {
        assertEquals(ListeningArrangement.Single(dial = true), arrange(466, 678, top = 44, bottom = 34))
    }

    @Test
    fun theOpenIphoneDuoPutsTheAyahLeftOfItsFoldAndTheControlsRight() {
        val open = arrange(951, 669, verticalFold(475, 669), top = 24, bottom = 20)
        assertEquals(ListeningArrangement.Panes(stageEnd = 459.dp, controlsStart = 491.dp, dial = true), open)
    }

    @Test
    fun aBookHalfOpenSplitsAtItsFoldAsWhenItLiesFlat() {
        val flat = arrange(951, 669, verticalFold(475, 669))
        val book = arrange(951, 669, verticalFold(475, 669, halfOpen = true))
        assertEquals(flat, book)
    }

    @Test
    fun theFoldIsFoundInsideTheInsets() {
        val open = assertIs<ListeningArrangement.Panes>(arrange(951, 669, verticalFold(475, 669), left = 47))
        assertEquals(475.dp - 47.dp - Gutter, open.stageEnd)
        assertEquals(475.dp - 47.dp + Gutter, open.controlsStart)
    }

    @Test
    fun aHingeKeepsBothPanesOffItsWholeWidth() {
        val open = assertIs<ListeningArrangement.Panes>(arrange(951, 669, verticalFold(475, 669, hinge = 20)))
        assertEquals(465.dp - Gutter, open.stageEnd)
        assertEquals(485.dp + Gutter, open.controlsStart)
    }

    @Test
    fun anOpenPixelFoldSplitsAtItsFoldThoughItIsTallerThanWide() {
        val open = assertIs<ListeningArrangement.Panes>(arrange(790, 820, verticalFold(395, 820), top = 32))
        assertEquals(395.dp - Gutter, open.stageEnd)
        assertTrue(open.dial)
    }

    @Test
    fun aVerticalFoldSplitsEvenALowWindow() {
        assertIs<ListeningArrangement.Panes>(arrange(900, 440, verticalFold(450, 440)))
    }

    @Test
    fun aTabletOnItsSideSplitsAtItsMiddle() {
        val tablet = arrange(1180, 820, top = 24, bottom = 20)
        assertEquals(ListeningArrangement.Panes(stageEnd = 574.dp, controlsStart = 606.dp, dial = true), tablet)
    }

    /** iOS tells of the turned window before the content is laid out in it. */
    @Test
    fun aPhoneBeingTurnedNeverLeavesTheControlsASliver() {
        val turned = WindowShape(DpSize(874.dp, 402.dp))
        val upright = DpRect(0.dp, 70.dp, 402.dp, 832.dp)
        assertIs<ListeningArrangement.Single>(listeningArrangement(turned, upright))
        assertIs<ListeningArrangement.Single>(listeningArrangement(turned, DpRect(0.dp, 70.dp, 460.dp, 832.dp)))
    }

    @Test
    fun aTabletHeldUprightIsOneColumn() {
        assertEquals(ListeningArrangement.Single(dial = true), arrange(820, 1180))
    }

    @Test
    fun onATableTheAyahIsAboveTheFoldAndTheControlsBelowIt() {
        val tabletop = arrange(669, 951, horizontalFold(475, 669), top = 32, bottom = 28)
        val stacked = assertIs<ListeningArrangement.Stacked>(tabletop)
        assertEquals(475.dp - 32.dp - Gutter, stacked.stageEnd)
        assertEquals(475.dp - 32.dp + Gutter, stacked.controlsStart)
        assertTrue(stacked.dial)
    }

    @Test
    fun aShortLowerHalfLeavesTheDialOut() {
        val laptop = assertIs<ListeningArrangement.Stacked>(arrange(820, 790, horizontalFold(395, 820), top = 24))
        assertEquals(false, laptop.dial)
    }

    @Test
    fun aFlatHorizontalFoldStillKeepsTheControlsOffIt() {
        assertIs<ListeningArrangement.Stacked>(arrange(669, 951, horizontalFold(475, 669, halfOpen = false)))
    }

    @Test
    fun aFoldNearAnEdgeLeavesOneScreen() {
        assertEquals(ListeningArrangement.Single(dial = true), arrange(700, 840, verticalFold(650, 840)))
        assertEquals(ListeningArrangement.Single(dial = true), arrange(669, 951, horizontalFold(900, 669)))
    }

    /** At rest the ayah goes to the middle of the screen, except where that would put it across a fold. */
    @Test
    fun onlyAFoldKeepsTheAyahFromTheMiddle() {
        fun split(
            width: Int,
            height: Int,
            fold: Fold? = null,
        ) = arrange(width, height, fold).splitByFold(WindowShape(DpSize(width.dp, height.dp), fold))
        assertEquals(false, split(1180, 820))
        assertEquals(false, split(874, 402))
        assertEquals(false, split(402, 874))
        assertTrue(split(951, 669, verticalFold(475, 669)))
        assertTrue(split(669, 951, horizontalFold(475, 669)))
    }
}
