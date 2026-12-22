package com.haithamassoli.aywabayan.ui.reader.rendering

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.AyahMarker
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.ui.testing.page10Line3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class PageHitTestTest {
    private val geometry = PageGeometry.portrait(width = 1080, height = 2340)
    private val page = page10Line3()

    // Line 3's highlight row spans y 280..409 of the image area.
    private val line3Y = 300f

    @Test
    fun aWordBoxOpensTheWord() {
        val hit = page.hitTest(geometry, x = 0.9f * 1080, y = line3Y)
        assertEquals(PageHit.Word(WordRef(AyahKey(2, 62), 18)), hit)
        assertEquals(AyahKey(2, 62), hit?.ayah)
    }

    @Test
    fun theMarkerOpensItsAyah() {
        // The marker frame of 2:62 is (242, 308)-(296, 380).
        assertEquals(PageHit.Ayah(AyahKey(2, 62)), page.hitTest(geometry, x = 260f, y = 340f))
    }

    @Test
    fun aGapBetweenWordsOpensTheAyahThere() {
        // Between word 2 (right 0.1427) and word 1 (left 0.1520) of 2:63.
        assertEquals(PageHit.Ayah(AyahKey(2, 63)), page.hitTest(geometry, x = 0.147f * 1080, y = line3Y))
    }

    @Test
    fun aMissedHintDoesNotRevealTheAyah() {
        assertNull(page.hitTest(geometry, x = 0.147f * 1080, y = line3Y, includeAyahGaps = false))
        val marker = page.hitTest(geometry, x = 260f, y = 340f, includeAyahGaps = false)
        assertEquals(PageHit.Ayah(AyahKey(2, 62)), marker)
    }

    @Test
    fun aNumberTheExerciseHidesTakesNoTouch() {
        fun hit(x: Float) =
            page.hitTest(geometry, x, y = 340f, includeAyahGaps = false, numberShown = { it != AyahKey(2, 62) })
        assertNull(hit(x = 260f))
        assertEquals(PageHit.Word(WordRef(AyahKey(2, 63), 1)), hit(x = 216f))
    }

    @Test
    fun theWholeRowBelongsToTheLine() {
        // Near the bottom of row 3, below the word glyphs but above row 4.
        assertEquals(PageHit.Word(WordRef(AyahKey(2, 62), 18)), page.hitTest(geometry, x = 0.9f * 1080, y = 408f))
    }

    @Test
    fun nothingOffTheText() {
        assertNull(page.hitTest(geometry, x = 500f, y = 10f))
        // Line 4 has no ayah in this fixture.
        assertNull(page.hitTest(geometry, x = 500f, y = 420f))
    }

    // 48 dp on this 3x screen. Around the frame (242, 308)-(296, 380) of 2:62 the touch area is (197, 280)-(341, 409).
    private val touch = 144

    @Test
    fun aTapOnTheDrawnNumberOpensItsAyah() {
        assertEquals(AyahKey(2, 62), page.markerTapAt(geometry, x = 260f, y = 340f, touch))
    }

    @Test
    fun aTapInTheFreeSpaceAroundTheNumberOpensItsAyah() {
        // Between the frame and word 24 of 2:62 (from x 308), and between word 1 of 2:63 (to x 230) and the frame.
        assertEquals(AyahKey(2, 62), page.markerTapAt(geometry, x = 300f, y = 344f, touch))
        assertEquals(AyahKey(2, 62), page.markerTapAt(geometry, x = 236f, y = 344f, touch))
        // Above the frame, still in its row.
        assertEquals(AyahKey(2, 62), page.markerTapAt(geometry, x = 269f, y = 290f, touch))
    }

    @Test
    fun theWordsOnBothSidesOfTheNumberWin() {
        // Inside the touch area, on word 1 of 2:63 and on word 24 of 2:62.
        assertNull(page.markerTapAt(geometry, x = 216f, y = 344f, touch))
        assertNull(page.markerTapAt(geometry, x = 324f, y = 344f, touch))
    }

    @Test
    fun theNeighbouringRowsAreNotTheNumbers() {
        assertNull(page.markerTapAt(geometry, x = 269f, y = 275f, touch))
        assertNull(page.markerTapAt(geometry, x = 269f, y = 412f, touch))
    }

    @Test
    fun anOrdinaryGapOrTheMarginIsNotANumber() {
        // Between words 2 and 1 of 2:63, far from the number.
        assertNull(page.markerTapAt(geometry, x = 0.147f * 1080, y = line3Y, touch))
        val nearEdge = page.copy(markers = listOf(AyahMarker(AyahKey(2, 63), 3, centerX = 0.05f, centerY = 0.5f)))
        assertEquals(AyahKey(2, 63), nearEdge.markerTapAt(geometry, x = 2f, y = 344f, touch))
        assertNull(nearEdge.markerTapAt(geometry, x = -2f, y = 344f, touch))
    }

    @Test
    fun theNearestNumberTakesATapWhereTwoTouchAreasMeet() {
        // Frames (243..297) and (351..405) with no words between them: their touch areas share x 306..342.
        val close =
            page.copy(
                lines = page.lines.map { it.copy(words = emptyList()) },
                markers =
                    listOf(
                        AyahMarker(AyahKey(2, 62), line = 3, centerX = 0.25f, centerY = 0.5f),
                        AyahMarker(AyahKey(2, 63), line = 3, centerX = 0.35f, centerY = 0.5f),
                    ),
            )
        assertEquals(AyahKey(2, 62), close.markerTapAt(geometry, x = 315f, y = 344f, touch))
        assertEquals(AyahKey(2, 63), close.markerTapAt(geometry, x = 335f, y = 344f, touch))
    }

    @Test
    fun theMemorizationIgnoresTheTouchArea() {
        // The practice hit test still knows only the drawn frame: next to it, a missed hint stays a miss.
        assertNull(page.hitTest(geometry, x = 300f, y = 344f, includeAyahGaps = false))
    }
}
