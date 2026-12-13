package com.haithamassoli.aywabayan.ui.reader

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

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
}
