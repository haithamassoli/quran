package com.haithamassoli.aywabayan.ui.progress

import androidx.compose.ui.geometry.Offset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DayGridTest {
    // Two weeks and three days: the third column is not full.
    private val grid = DayGrid(count = 17, cell = 16f, gap = 4f, head = 20f, edge = 3f)
    private val middle = Offset(8f, 8f)

    @Test
    fun aPressOnADayChoosesIt() {
        for (index in 0 until grid.count) assertEquals(index, grid.nearest(grid.corner(index) + middle))
    }

    @Test
    fun theNewestWeekIsAtTheLeftEdge() {
        assertEquals(grid.edge, grid.corner(16).x)
        assertTrue(grid.corner(0).x > grid.corner(7).x)
    }

    @Test
    fun aPressBesideTheDaysChoosesTheNearest() {
        val sunday = grid.corner(8)
        assertEquals(8, grid.nearest(sunday + Offset(-1f, 8f)))
        assertEquals(15, grid.nearest(sunday + Offset(-3f, 8f)))
        assertEquals(7, grid.nearest(Offset(grid.corner(7).x + 8f, 0f)))
        // A day of this week that has not come.
        assertEquals(16, grid.nearest(Offset(0f, grid.height)))
    }
}
