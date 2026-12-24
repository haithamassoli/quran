package com.haithamassoli.aywabayan.ui.reader

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReaderPositionTest {
    // The upper fragment belongs to the previous page. Only the vertical layout needs its offset.
    private val stopped = ReadingAnchor(page = 322, first = 321, offset = 600)

    @Test
    fun returningToVerticalReadingKeepsBothFragments() {
        val position = ReaderPosition(stopped, vertical = true)
        val list = assertNotNull(position.list)
        assertEquals(321, list.firstVisibleItemIndex)
        assertEquals(600, list.firstVisibleItemScrollOffset)
        assertEquals(322, position.settledPage)
    }

    @Test
    fun switchingToPageTurnsKeepsThePageAtTheCentre() {
        val position = ReaderPosition(stopped, vertical = false)
        assertEquals(322, position.currentPage)
        assertEquals(322, position.pager.settledPage)
    }

    @Test
    fun facingPagesOpenThePairOfTheExactPage() {
        // Index 321 is page 322, the left page beside 321.
        val left = ReaderPosition(ReadingAnchor(321), vertical = false, spread = true)
        assertEquals(160, left.pager.currentPage)
        assertEquals(321, left.currentPage)
        assertTrue(left.shows(320))
        assertTrue(left.shows(321))
        assertFalse(left.shows(322))
        assertEquals(302, left.pager.pageCount)
    }

    @Test
    fun theTextMushafAndTheMushafShareThePageButNotTheRow() {
        val inText = ReadingAnchor(page = 322, first = 3700, offset = 40, inText = true)
        val text = ReaderPosition(inText, vertical = true, textPages = true)
        assertNull(text.list)
        assertEquals(322, text.currentPage)
        // Row 3700 of the text is no page of the mushaf.
        val mushaf = assertNotNull(ReaderPosition(inText, vertical = true).list)
        assertEquals(322, mushaf.firstVisibleItemIndex)
        assertEquals(0, mushaf.firstVisibleItemScrollOffset)
        // Nor is the mushaf's half-read page above a row of the text.
        assertEquals(
            322,
            assertNotNull(ReaderPosition(stopped, vertical = true, textPages = true).column).currentPage - 1,
        )
    }

    @Test
    fun aPlaceIsNotSavedBeforeTheTextIsLaidOut() {
        assertNull(ReaderPosition(stopped, vertical = true, textPages = true).anchor())
        assertEquals(ReadingAnchor(322), ReaderPosition(stopped, vertical = false, textPages = true).anchor())
    }
}
