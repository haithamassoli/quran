package com.haithamassoli.aywabayan.ui.pack

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

internal class OrnamentPixelsTest {
    /** The edge of a gold leaf stays gold: the clear pixels beside it are black underneath, and must not darken it. */
    @Test
    fun halvingFadesAnEdgeWithoutDarkeningIt() {
        val half = OrnamentPixels(intArrayOf(GOLD, CLEAR, GOLD, CLEAR), width = 2).halved()

        assertContentEquals(intArrayOf(0x80C8A050.toInt()), half.argb)
    }

    @Test
    fun halvingMixesTheColoursOfAnOpaqueDrawing() {
        val half = OrnamentPixels(intArrayOf(WHITE, BLACK, BLACK, WHITE), width = 2).halved()

        assertContentEquals(intArrayOf(0xFF808080.toInt()), half.argb)
    }

    /** The quarter's frame is 1983 pixels wide: its rows must not slide one pixel further each. */
    @Test
    fun halvingAnOddWidthKeepsTheRowsInLine() {
        val rows = List(4) { listOf(GOLD, GOLD, WHITE, WHITE, BLACK) }.flatten().toIntArray()

        val half = OrnamentPixels(rows, width = 5).halved()

        assertEquals(2, half.width)
        assertContentEquals(intArrayOf(GOLD, WHITE, GOLD, WHITE), half.argb)
    }

    @Test
    fun theRightEndHasTheLastColumnsOfEveryRow() {
        val frame = OrnamentPixels(intArrayOf(1, 2, 3, 4, 5, 6), width = 3)

        val end = frame.rightEnd(columns = 2)

        assertEquals(2, end.width)
        assertContentEquals(intArrayOf(2, 3, 5, 6), end.argb)
    }

    private companion object {
        const val GOLD = 0xFFC8A050.toInt()
        const val WHITE = 0xFFFFFFFF.toInt()
        const val BLACK = 0xFF000000.toInt()
        const val CLEAR = 0
    }
}
