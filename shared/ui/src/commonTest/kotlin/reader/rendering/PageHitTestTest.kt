package com.haithamassoli.aywabayan.ui.reader.rendering

import com.haithamassoli.aywabayan.core.AyahKey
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
}
