package com.haithamassoli.aywabayan.ui.reader

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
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
}
