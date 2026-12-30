package com.haithamassoli.aywabayan.reading

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** How many wirds «وردي» lists at the sizes launchers give it, upright and held sideways. */
class WirdGridTest {
    @Test
    fun fourCellsByTwoListWhatFitsAndSayHowManyMoreThereAre() {
        val grid = wirdGrid(wirds = 4, width = 350, height = 200)
        assertEquals(3, grid.shown)
        assertTrue(grid.headed)
        assertTrue(grid.note)
        // The days of the week never cost a wird its row.
        assertFalse(grid.week)
        assertTrue(wirdGrid(wirds = 2, width = 350, height = 200).week)
    }

    @Test
    fun aTallWidgetListsThemAllWithTheWeekAndWhatWaits() {
        val grid = wirdGrid(wirds = 4, width = 350, height = 320, waiting = true)
        assertEquals(4, grid.shown)
        assertTrue(grid.week)
        assertTrue(grid.note)
        // Nothing is left out and nothing waits.
        assertFalse(wirdGrid(wirds = 4, width = 350, height = 320).note)
    }

    @Test
    fun aLargeWidgetLeadsToTheReadyWirdsAndRowsNeverPayForIt() {
        assertTrue(wirdGrid(wirds = 3, width = 350, height = 400).link)
        assertFalse(wirdGrid(wirds = 2, width = 350, height = 200).link)
        assertFalse(wirdGrid(wirds = 8, width = 350, height = 400).link)
    }

    @Test
    fun aPhoneHeldSidewaysHasThemBesideEachOther() {
        val grid = wirdGrid(wirds = 4, width = 530, height = 110)
        assertEquals(2 to 2, grid.lines to grid.columns)
        assertFalse(grid.headed)
        assertTrue(grid.side > 0)
        // Two lie under each other, whose texts are then longer.
        assertEquals(1, wirdGrid(wirds = 2, width = 530, height = 110).columns)
    }

    @Test
    fun everySizeShowsAWirdInRowsAFingerCanHitAndNoneIsCut() {
        val sizes = (230..900 step 10).flatMap { width -> (40..700 step 10).map { width to it } }
        val days = (2..8).flatMap { wirds -> listOf(0.85f, 1f, 1.3f, 2f).map { wirds to it } }
        for ((width, height) in sizes) {
            for ((wirds, font) in days) {
                val grid = wirdGrid(wirds, width, height, font, waiting = true)
                val case = "$wirds wirds in ${width}x$height at $font: $grid"
                assertTrue(grid.shown >= 1, case)
                assertTrue(grid.lines * grid.cellHeight + taken(grid, font) <= height, case)
                assertTrue(grid.columns * grid.cellWidth + grid.side <= width, case)
                // One cell of a phone held sideways can be lower than any row should be.
                assertTrue(grid.cellHeight >= 44 || height < 60, case)
                // No line is left empty.
                assertTrue(grid.shown - wirds < grid.columns, case)
            }
        }
    }

    @Test
    fun aLargerFontTakesHigherRowsAndSoFewer() {
        assertEquals(2, wirdGrid(wirds = 4, width = 350, height = 200, fontScale = 1.3f).shown)
        // The largest does not end at a single one.
        assertEquals(2, wirdGrid(wirds = 4, width = 350, height = 200, fontScale = 2f).shown)
    }

    /** What stands over and under the rows, as the layouts have it at the most the texts grow. */
    private fun taken(
        grid: WirdGrid,
        font: Float,
    ): Int {
        val scale = font.coerceIn(1f, 1.3f)
        return listOf(
            if (grid.headed) (24 * scale).toInt() else 0,
            if (grid.week) 56 else 0,
            if (grid.note) (20 * scale).toInt() else 0,
            grid.spare,
        ).sum()
    }
}
