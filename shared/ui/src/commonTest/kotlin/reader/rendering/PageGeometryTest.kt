package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.ui.unit.IntRect
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.AyahMarker
import com.haithamassoli.aywabayan.core.mushaf.AyahSegment
import com.haithamassoli.aywabayan.core.mushaf.SurahHeaderFrame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The numbers are the ones measured on a Galaxy S23 (1080×2340) in `ayahapp-re/specs/01-mushaf-page.md`. */
internal class PageGeometryTest {
    private val s23 = PageGeometry.portrait(width = 1080, height = 2340)

    @Test
    fun portraitS23MatchesTheAyahApp() {
        assertEquals(1080, s23.imageWidth)
        assertEquals(1987, s23.imageHeight)
        assertEquals(64, s23.headerHeight)
        assertEquals(1022, s23.headerFooterWidth)
        assertEquals(29, s23.headerFooterLeft)
        assertEquals(0, s23.imageLeft)
        assertEquals(112, s23.headerTop)
        assertEquals(176, s23.imageTop)
        assertEquals(2163, s23.footerTop)
        assertFalse(s23.scrolls)
    }

    @Test
    fun linesUseTheFractionalPitchAndRowsTheIntegerPitch() {
        assertEquals(174, s23.lineHeight)
        assertEquals(129.5f, s23.linePitch)
        assertEquals(129, s23.rowPitch)
        assertEquals(0, s23.lineTop(1))
        assertEquals(129, s23.lineTop(2))
        assertEquals(1813, s23.lineTop(15))
        // Line 3 of page 10: y = 176 + 258 + 22 = 456 on screen, as in the screenshot.
        assertEquals(280, s23.rowTop(3))
    }

    @Test
    fun sectionRectanglesTileTheRows() {
        val rect = s23.segmentRect(AyahSegment(line = 3, left = 0.221409f, right = 1f))
        assertEquals(IntRect(left = 239, top = 280, right = 1080, bottom = 409), rect)
        val next = s23.segmentRect(AyahSegment(line = 4, left = 0f, right = 1f))
        assertEquals(rect.bottom, next.top)
    }

    @Test
    fun markersMatchTheScreenshot() {
        assertEquals(54, s23.markerWidth)
        assertEquals(72, s23.markerHeight)
        // 2:62 and 2:64 on page 10 as in the screenshot (the image area starts at y = 176): (242, 484), (817, 1003).
        val marker62 = s23.markerRect(AyahMarker(AyahKey(2, 62), line = 3, centerX = 0.248909f, centerY = 0.496732f))
        assertEquals(IntRect(left = 242, top = 308, right = 296, bottom = 380), marker62)
        val marker64 = s23.markerRect(AyahMarker(AyahKey(2, 64), line = 7, centerX = 0.781846f, centerY = 0.508632f))
        assertEquals(IntRect(left = 817, top = 827, right = 871, bottom = 899), marker64)
    }

    @Test
    fun aMarkerTakesAFingerWideTouchAreaInsideItsRow() {
        // 48 dp on the S23 is 144 px around the centre (269, 344) of the frame (242, 308)-(296, 380).
        val marker62 = AyahMarker(AyahKey(2, 62), line = 3, centerX = 0.248909f, centerY = 0.496732f)
        val touch = s23.markerTouchRect(marker62, touchSize = 144)
        // Line 3's row is 280..409: the area stops there instead of reaching the lines above and below.
        assertEquals(IntRect(left = 197, top = 280, right = 341, bottom = 409), touch)
        // The drawn frame is untouched.
        assertEquals(IntRect(left = 242, top = 308, right = 296, bottom = 380), s23.markerRect(marker62))
    }

    @Test
    fun aMarkerTouchAreaStopsAtTheImageButNeverShrinksTheFrame() {
        val nearEdge = AyahMarker(AyahKey(2, 62), line = 3, centerX = 0.05f, centerY = 0.496732f)
        assertEquals(0, s23.markerTouchRect(nearEdge, touchSize = 144).left)
        val pastEdge = AyahMarker(AyahKey(2, 62), line = 3, centerX = 0.02f, centerY = 0.496732f)
        assertEquals(s23.markerRect(pastEdge).left, s23.markerTouchRect(pastEdge, touchSize = 144).left)
        // A touch size under the frame's keeps the frame.
        val marker = AyahMarker(AyahKey(2, 62), line = 3, centerX = 0.5f, centerY = 0.5f)
        assertEquals(s23.markerRect(marker), s23.markerTouchRect(marker, touchSize = 20))
    }

    @Test
    fun chapterFramesAreCentred() {
        assertEquals(1038, s23.chapterFrameWidth)
        assertEquals(116, s23.chapterFrameHeight)
        val frame = s23.chapterFrameRect(SurahHeaderFrame(surah = 1, line = 4, centerY = 0.5f))
        assertEquals(IntRect(left = 21, top = 416, right = 1059, bottom = 532), frame)
    }

    @Test
    fun headerAndFooterSizes() {
        assertEquals(37.12f, s23.headerTextSize, 0.001f)
        assertEquals(56.32f, s23.footerFrameHeight, 0.001f)
    }

    @Test
    fun footerFrameSitsOnTheOuterEdge() {
        val left = s23.footerFrameRect(sourceWidth = 831, sourceHeight = 342, isRightPage = false)
        assertEquals(0f, left.left)
        assertEquals(136.85f, left.width, 0.01f)
        assertEquals(3.84f, left.top, 0.01f)
        val right = s23.footerFrameRect(sourceWidth = 831, sourceHeight = 342, isRightPage = true)
        assertEquals(1022f, right.right, 0.01f)
        // The page number is centred in the frame.
        assertEquals(left.center.x, s23.footerTextCenterX(PageGeometry.PAGE_NUMBER_OFFSET, isRightPage = false), 0.01f)
        assertEquals(right.center.x, s23.footerTextCenterX(PageGeometry.PAGE_NUMBER_OFFSET, isRightPage = true), 0.01f)
    }

    @Test
    fun lineAtFollowsTheRows() {
        assertNull(s23.lineAt(21f))
        assertEquals(1, s23.lineAt(22f))
        assertEquals(1, s23.lineAt(150.9f))
        assertEquals(2, s23.lineAt(151f))
        assertEquals(15, s23.lineAt(1956f))
        assertNull(s23.lineAt(1957f))
    }

    @Test
    fun wideTabletsArePillarBoxed() {
        val tablet = PageGeometry.portrait(width = 1600, height = 2560)
        assertEquals(1505, tablet.imageWidth)
        assertEquals(2408, tablet.imageHeight)
        assertEquals(76, tablet.headerHeight)
        assertEquals(0, tablet.headerTop)
        assertEquals(47, tablet.imageLeft)
    }

    @Test
    fun landscapeScrollsDownToItsFooter() {
        val landscape = PageGeometry.of(width = 2340, height = 1080, density = 2.625f)
        assertTrue(landscape.scrolls)
        assertEquals(2270, landscape.imageWidth)
        assertEquals(3996, landscape.imageHeight)
        assertEquals(90, landscape.headerHeight)
        assertEquals(2148, landscape.headerFooterWidth)
        assertEquals(45, landscape.headerTop)
        assertEquals(135, landscape.imageTop)
        // Under the last line, not over the lines on screen.
        assertEquals(135 + 3996, landscape.footerTop)
        assertEquals(4266, landscape.contentHeight)
    }

    /** One half of a Galaxy S23 on its side, 2340 × 1080 px at 3 px per dp, with a 4 dp gutter at the spine. */
    private fun s23Facing(
        isRightPage: Boolean,
        outerMargin: Int = 0,
    ) = PageGeometry.facing(width = 1170, height = 1080, isRightPage, gutter = 12, outerMargin = outerMargin)

    @Test
    fun facingPageLinesFillTheHeightBesideTheSpine() {
        val right = s23Facing(isRightPage = true)
        assertEquals(655, right.imageWidth)
        assertEquals(1048, right.imageHeight)
        assertEquals(16, right.imageTop)
        assertEquals(12, right.imageLeft)
        assertFalse(right.scrolls)
        assertEquals(1080, right.contentHeight)
        val left = s23Facing(isRightPage = false)
        assertEquals(1170 - 12 - 655, left.imageLeft)
        // The tajweed glyphs keep the measure of a full line.
        assertEquals(PageGeometry.portrait(655, 1300).headerFooterWidth, right.lineTextWidth)
    }

    @Test
    fun facingPageLabelsStandInTheOuterMarginByThePage() {
        val right = s23Facing(isRightPage = true, outerMargin = 90)
        // The labels column of the right page runs from beside its lines to the cutout margin.
        assertEquals(12 + 655 + 32, right.headerFooterLeft)
        assertEquals(1170 - 90, right.headerFooterLeft + right.headerFooterWidth)
        assertEquals(right.imageTop, right.headerTop)
        assertEquals(right.imageTop + right.imageHeight, right.footerTop + right.headerHeight)
        // Against the page: the left side of the right page's column, the right side of the left page's.
        assertFalse(right.labelsOnRight(isRightPage = true))
        assertEquals(0f, right.footerFrameRect(sourceWidth = 831, sourceHeight = 342, isRightPage = true).left)
        val left = s23Facing(isRightPage = false, outerMargin = 90)
        assertEquals(90, left.headerFooterLeft)
        assertEquals(left.imageLeft - 32, left.headerFooterLeft + left.headerFooterWidth)
        assertTrue(left.labelsOnRight(isRightPage = false))
    }

    @Test
    fun facingPagesOfAPhoneDecodeTheirLinesAtHalfSizeUnlessThatWouldStretchThem() {
        // The S23 (655 px) and the iPhone 11 draw the lines at less than half their 1440 px.
        assertEquals(2, PageGeometry.lineMaskSample(s23Facing(isRightPage = true).imageWidth))
        assertEquals(2, PageGeometry.lineMaskSample(720))
        // A phone with a 1440 px short side draws them about 875 px wide: 720 would be stretched.
        assertEquals(1, PageGeometry.lineMaskSample(721))
    }

    @Test
    fun aNarrowMarginShrinksTheLabelsAndThenThePage() {
        val narrow = PageGeometry.facing(width = 900, height = 1080, isRightPage = true, gutter = 12, outerMargin = 90)
        assertTrue(narrow.imageWidth < 655)
        assertTrue(narrow.headerFooterWidth >= narrow.imageWidth * PageGeometry.MIN_LABEL_SHARE - 1)
        // The widest footer, a quarter's frame, still fits the column.
        val quarter = narrow.footerFrameRect(sourceWidth = 1983, sourceHeight = 342, isRightPage = true)
        assertTrue(quarter.width <= narrow.headerFooterWidth, "$quarter in ${narrow.headerFooterWidth}")
    }

    @Test
    fun landscapeWidthIsCappedAt1080Dp() {
        val wide = PageGeometry.landscape(width = 4000, density = 2f)
        assertEquals(2160, wide.imageWidth)
    }
}
