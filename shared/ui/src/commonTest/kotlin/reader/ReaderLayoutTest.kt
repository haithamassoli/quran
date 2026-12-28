package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.Fold
import com.haithamassoli.aywabayan.ui.testing.horizontalFold
import com.haithamassoli.aywabayan.ui.testing.verticalFold
import com.haithamassoli.aywabayan.ui.testing.window
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The windows the reader is laid out for, in dp (points on iOS), and where its bars and pages go in each. */
class ReaderLayoutTest {
    private val phone = window(402, 874)
    private val phoneSideways = window(874, 402)
    private val cover = window(466, 678)
    private val duoOpen = window(951, 669, verticalFold(475, 669))
    private val duoBook = window(951, 669, verticalFold(475, 669, halfOpen = true))
    private val duoTabletop = window(669, 951, horizontalFold(475, 669, halfOpen = true))
    private val duoSidewaysFlat = window(669, 951, horizontalFold(475, 669, halfOpen = false))
    private val pixelFold = window(790, 820, verticalFold(395, 820))
    private val tablet = window(1180, 820)
    private val tabletUpright = window(820, 1180)

    @Test
    fun aPhoneHeldUprightKeepsItsBars() {
        assertEquals(ReaderChrome.BARS, readerChrome(phone))
        assertFalse(fitsSpread(phone))
    }

    @Test
    fun theIndexShowsTheSystemBarsOverMemorizationAndOverHiddenBars() {
        fun shown(
            bars: Boolean,
            practicing: Boolean,
            index: Boolean,
        ) = systemBarsShown(bars, practicing, searching = false, indexOpen = index, phone)

        assertFalse(shown(bars = true, practicing = true, index = false))
        assertTrue(shown(bars = true, practicing = true, index = true))
        // The bars hide by themselves a second after the reader opens, also under an index opened before that.
        assertTrue(shown(bars = false, practicing = false, index = true))
        assertFalse(shown(bars = false, practicing = false, index = false))
    }

    @Test
    fun theIndexLeavesTheStatusBarOfACoverScreenHiddenWhereItLiesOverTheTabs() {
        val shown = systemBarsShown(barsVisible = true, practicing = false, searching = false, indexOpen = true, cover)
        assertEquals(!statusBarOverCoverRails, shown)
    }

    @Test
    fun wideWindowsHaveARailAtEachSide() {
        listOf(phoneSideways, duoOpen, duoBook, duoSidewaysFlat, pixelFold, tablet, tabletUpright).forEach {
            assertEquals(ReaderChrome.RAILS, readerChrome(it), "$it")
        }
    }

    @Test
    fun theCoverScreenStacksBothRailsAtTheRight() {
        assertEquals(ReaderChrome.COVER_RAILS, readerChrome(cover))
        assertTrue(ReaderChrome.COVER_RAILS.rails)
        assertFalse(ReaderChrome.BARS.rails)
    }

    @Test
    fun aNarrowWindowTooLowToStackTheRailsHasOneAtEachSide() {
        listOf(window(500, 400), window(400, 440), window(560, 500)).forEach {
            assertEquals(ReaderChrome.RAILS, readerChrome(it), "$it")
            assertTrue(tooLowToStack(it), "$it")
        }
        listOf(cover, phoneSideways, tablet).forEach { assertFalse(tooLowToStack(it), "$it") }
    }

    @Test
    fun aSheetOpensInTheHalfThatDoesNotShowItsAyah() {
        assertEquals(
            0.dp..590.dp,
            readerSheetPane(tablet, spread = true, alone = false, page = 49),
            "the page on the right",
        )
        assertEquals(
            590.dp..1180.dp,
            readerSheetPane(tablet, spread = true, alone = false, page = 50),
            "the page on the left",
        )
        assertEquals(
            0.dp..590.dp,
            readerSheetPane(tablet, spread = false, alone = false, page = 50),
            "beside its text, or alone",
        )
        assertEquals(0.dp..590.dp, readerSheetPane(tablet, spread = true, alone = false, page = null))
        assertEquals(
            590.dp..1180.dp,
            readerSheetPane(tablet, spread = false, alone = false, page = null, sizesText = true),
            "the size of the text on the left",
        )
        // The scrolling page, 230 to 950 dp here, keeps the right half of its lines.
        assertTrue(readerSheetPane(tablet, spread = false, alone = true, page = 50)!!.endInclusive < 590.dp)
        listOf(phone, phoneSideways, tabletUpright, cover).forEach {
            assertNull(readerSheetPane(it, spread = true, alone = false, page = 50), "$it")
        }
    }

    @Test
    fun noSheetLiesOnTheHinge() {
        val shape = window(960, 700, verticalFold(470, 700, hinge = 20))
        assertEquals(470.dp, readerSheetPane(shape, spread = true, alone = false, page = 49)?.endInclusive)
        assertEquals(490.dp, readerSheetPane(shape, spread = true, alone = false, page = 50)?.start)
        assertEquals(395.dp, readerSheetPane(pixelFold, spread = false, alone = true, page = 50)?.endInclusive)
    }

    @Test
    fun aScreenOnItsLowerHalfPutsTheToolbarBelowTheFold() {
        assertEquals(ReaderChrome.TABLETOP, readerChrome(duoTabletop))
        assertFalse(ReaderChrome.TABLETOP.rails)
        assertFalse(fitsSpread(duoTabletop))
    }

    @Test
    fun inTheTabletopPoseThePageAndTheToolbarKeepClearOfTheHingeBand() {
        assertEquals(TabletopSplit(469.dp, 481.dp), tabletopSplit(duoTabletop))
        val band = Fold(DpRect(0.dp, 465.dp, 669.dp, 485.dp), vertical = false, halfOpen = true)
        assertEquals(TabletopSplit(459.dp, 491.dp), tabletopSplit(window(669, 951, band)))
        assertNull(tabletopSplit(duoSidewaysFlat), "lying flat")
        assertNull(tabletopSplit(duoOpen), "a vertical fold")
    }

    @Test
    fun railsEndAtAboutThreeQuartersOfATallEnoughWindow() {
        val band = railBand(669.dp, 12.dp, 645.dp)
        assertTrue(band.anchored)
        assertEquals(12.dp, band.top)
        assertTrue(band.bottom in 480.dp..510.dp, "${band.bottom}")
    }

    @Test
    fun railsAreCentredInAWindowTooShortForTheLowerPart() {
        // A phone on its side, between its status bar and its home indicator.
        val band = railBand(402.dp, 12.dp, 369.dp)
        assertFalse(band.anchored)
        assertEquals(12.dp, band.top)
        assertEquals(369.dp, band.bottom)
        assertEquals(357.dp, band.height)
    }

    @Test
    fun railsNeverEndBelowTheNavigationBar() {
        val band = railBand(1180.dp, 36.dp, 800.dp)
        assertTrue(band.anchored)
        assertEquals(800.dp, band.bottom)
    }

    @Test
    fun theCoverRailsKeepClearOfTheRoundedCorners() {
        val band = coverBand(678.dp, topInset = 0.dp, bottomInset = 0.dp)
        assertEquals(60.dp, band.top)
        assertEquals(618.dp, band.bottom)
        assertFalse(band.anchored)
        // A status bar taller than the corners wins.
        assertEquals(70.dp, coverBand(678.dp, topInset = 70.dp, bottomInset = 0.dp).top)
    }

    @Test
    fun anOpenFoldingPhoneShowsFacingPages() {
        assertTrue(fitsSpread(duoOpen))
        assertTrue(fitsSpread(duoBook))
        // Taller than wide, but each half holds a page.
        assertTrue(fitsSpread(pixelFold))
        assertTrue(fitsSpread(tablet))
    }

    @Test
    fun oneHalfTooNarrowForAPageKeepsOnePage() {
        assertFalse(fitsSpread(phoneSideways))
        assertFalse(fitsSpread(cover))
        assertFalse(fitsSpread(tabletUpright))
        assertFalse(fitsSpread(duoSidewaysFlat))
        // A small foldable: each half under 300 dp.
        assertFalse(fitsSpread(window(560, 700, verticalFold(280, 700))))
    }

    @Test
    fun aPhoneOnItsSideMayShowTwoCompactPages() {
        val galaxyS23 = window(780, 360)
        val iPhone11 = window(896, 414)
        val iPhoneSe = window(667, 375)
        listOf(phoneSideways, galaxyS23, iPhone11, iPhoneSe).forEach {
            assertTrue(fitsCompactSpread(it), "$it")
            assertFalse(fitsSpread(it), "$it")
        }
    }

    @Test
    fun windowsWithTheirOwnRulesNeverShowCompactPages() {
        // Two full pages by themselves.
        listOf(tablet, duoOpen, duoBook, pixelFold).forEach { assertFalse(fitsCompactSpread(it), "$it") }
        // Upright, folded along its width, or too close to a square for labels beside two pages.
        listOf(phone, tabletUpright, cover, duoTabletop, duoSidewaysFlat, window(800, 600)).forEach {
            assertFalse(fitsCompactSpread(it), "$it")
        }
    }

    @Test
    fun onlyAPhoneOffersTwoCompactPages() {
        // Settings is often opened upright: the phone turned on its side is what counts.
        assertTrue(offersCompactSpread(phone))
        assertTrue(offersCompactSpread(phoneSideways))
        assertTrue(offersCompactSpread(window(360, 780)))
        listOf(tablet, tabletUpright, pixelFold, duoOpen, cover).forEach { assertFalse(offersCompactSpread(it), "$it") }
    }

    @Test
    fun facingPagesMeetAtTheFoldWithAGutter() {
        val seam = spreadSeam(duoOpen)!!
        val spread = spreadLayout(951.dp, 669.dp, seam, margin = 0.dp, railRoom = railRoom(0.dp))
        assertEquals(475.dp - SpreadGutter, spread.leftPage + spread.pageWidth)
        assertEquals(475.dp + SpreadGutter, spread.rightPage)
        // About 380 dp a page, and room left at the outer edges for the rails.
        assertTrue(spread.pageWidth in 370.dp..401.dp, "${spread.pageWidth}")
        assertTrue(spread.leftPage >= railRoom(0.dp), "${spread.leftPage}")
        assertTrue(951.dp - (spread.rightPage + spread.pageWidth) >= railRoom(0.dp))
    }

    @Test
    fun aFoldOffTheMiddleStillHasThePagesMeetOnIt() {
        val shape = window(900, 700, verticalFold(420, 700, hinge = 20))
        val seam = spreadSeam(shape)!!
        val spread = spreadLayout(900.dp, 700.dp, seam, margin = 0.dp)
        assertEquals(420.dp - SpreadGutter, spread.leftPage + spread.pageWidth)
        assertEquals(440.dp + SpreadGutter, spread.rightPage)
        // Both pages as wide as the narrower half allows.
        assertEquals(420.dp - SpreadGutter, spread.pageWidth)
        assertTrue(spread.rightPage + spread.pageWidth <= 900.dp)
    }

    @Test
    fun pagesThatWouldShrinkMuchLetTheRailsFloatOverTheirMargin() {
        val seam = spreadSeam(pixelFold)!!
        val withRails = spreadLayout(790.dp, 820.dp, seam, margin = 0.dp, railRoom = railRoom(0.dp))
        val alone = spreadLayout(790.dp, 820.dp, seam, margin = 0.dp)
        assertEquals(alone, withRails)
        assertEquals(395.dp - SpreadGutter, withRails.pageWidth)
    }

    @Test
    fun aTabletSpreadIsCentredWithoutAGutterAsBefore() {
        val spread = spreadLayout(1180.dp, 820.dp, seam = null, margin = 0.dp, railRoom = railRoom(0.dp))
        assertEquals(spread.pageWidth, 820.dp * SPREAD_PAGE_RATIO)
        assertEquals(590.dp, spread.rightPage)
        assertEquals(590.dp, spread.leftPage + spread.pageWidth)
    }

    @Test
    fun aNotchKeepsTheOuterEdgeOfTheSpreadClear() {
        val spread = spreadLayout(1000.dp, 900.dp, seam = null, margin = 50.dp)
        assertEquals(450.dp, spread.pageWidth)
        assertEquals(50.dp, spread.leftPage)
    }

    @Test
    fun theSessionRowStaysInTheLeftHalfOfTwoPanes() {
        val span = sessionSpan(ReaderChrome.RAILS, 951.dp, seamStart(duoOpen), leftInset = 0.dp, rightInset = 0.dp)
        assertEquals(railRoom(0.dp), span.start)
        assertEquals(475.dp - FloatingBarMargin, span.endInclusive)
        assertTrue(span.width() >= 360.dp, "${span.width()}")
    }

    @Test
    fun theSessionRowIsCentredBetweenTheRailsOfOnePane() {
        // A phone on its side has a spine but shows one page across it: the row is not kept to half a phone.
        assertNull(seamStart(phoneSideways))
        val span = sessionSpan(ReaderChrome.RAILS, 874.dp, seamStart(phoneSideways), 59.dp, 59.dp)
        assertEquals(railRoom(59.dp), span.start)
        assertEquals(span.start, 874.dp - span.endInclusive)
    }

    @Test
    fun theSessionRowOfATabletSpreadStaysInTheLeftHalf() {
        assertEquals(590.dp, seamStart(tablet))
    }

    @Test
    fun theSessionRowOfACoverScreenKeepsLeftOfItsRails() {
        val span = sessionSpan(ReaderChrome.COVER_RAILS, 466.dp, seamStart(cover), 0.dp, 0.dp)
        assertEquals(FloatingBarMargin, span.start)
        assertEquals(466.dp - railRoom(0.dp), span.endInclusive)
    }

    @Test
    fun theSessionRowOfALowNarrowWindowRunsBelowItsRails() {
        val span = sessionSpan(ReaderChrome.RAILS, 360.dp, seamStart = null, 0.dp, 0.dp, low = true)
        assertEquals(FloatingBarMargin, span.start)
        assertEquals(360.dp - FloatingBarMargin, span.endInclusive)
    }

    private fun ClosedRange<Dp>.width() = endInclusive - start
}
