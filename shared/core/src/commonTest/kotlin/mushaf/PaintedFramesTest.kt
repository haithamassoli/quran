package com.haithamassoli.aywabayan.core.mushaf

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PaintedFramesTest {
    private fun painted(
        vararg row: Long,
        kind: FrameKind = FrameKind.SURAH,
        paint: FramePaint = FramePaint.GREEN,
        night: Boolean = false,
    ): List<String> =
        IntArray(row.size) { row[it].toInt() }
            .also { paintFrame(it, width = it.size, kind = kind, paint = paint, night = night) }
            .map { it.toHexString() }

    @Test
    fun aVineKeepsAPaleRimWhereItsOutlineSoftens() {
        // Halfway from the brown outline to the white vine is nearly the buds' colour, which turns pink.
        val row = painted(OUTLINE, 0xFFC4A98A, VINE, VINE)

        assertEquals(listOf("ff24312a", "fffffcf7"), listOf(row[0], row[2]))
        val (red, green, blue) = row[1].drop(2).chunked(2).map { it.hexToInt() }
        assertTrue(red in 0x80..0xA8 && green in 0x80..0xA8 && blue in 0x80..0xA8, "not a grey: ${row[1]}")
    }

    @Test
    fun whatIsClearStaysClearAndTheOuterEdgeFadesIntoIt() {
        val (clear, soft, line) = painted(0, 0x80885822, OUTLINE)

        assertEquals("00000000", clear)
        assertEquals("8024312a", soft)
        assertEquals("ff24312a", line)
    }

    @Test
    fun aHalfClearPartIsKnownAsADecoderRoundsIt() {
        // The ground as the pack has it, and as a canvas or a premultiplied bitmap gives it back.
        assertEquals(listOf("ff40a165", "ff40a165"), painted(0x4A8A561F, 0x4A8A551F))
        // Close around a flower the same brown is less clear, and another part.
        assertEquals(listOf("ff2e8850"), painted(0x6B8A561F))
    }

    /** The painter remembers some 4,000 mixes: of these 10,000 edges, one often takes the place of another. */
    @Test
    fun anEdgeIsPaintedTheSameWhateverWasPaintedBefore() {
        val edges =
            (0x9A..0xB9).flatMap { red ->
                (0x60..0x7F).flatMap { green -> (0x30..0x39).map { rgb(red, green, it) } }
            }

        fun paintedBesideAVine(edges: List<Long>) =
            painted(*edges.flatMap { listOf(VINE, it, VINE) }.toLongArray()).filterIndexed { at, _ -> at % 3 == 1 }
        val painted = paintedBesideAVine(edges)

        assertEquals(painted, paintedBesideAVine(edges.reversed()).reversed())
        assertTrue(painted.distinct().size > 10, "not painted as edges")
    }

    @Test
    fun aNumberStandsOnThePaleFieldNotOnAPetal() {
        assertEquals(listOf("ffbcdecb"), painted(PETAL))
        assertEquals(listOf("ffd9e7d0"), painted(PETAL, kind = FrameKind.AYAH))
        assertEquals(listOf("ff1c2620"), painted(PETAL, kind = FrameKind.PAGE, night = true))
    }

    @Test
    fun eachThemeHasItsOwnGroundByDayAndByNight() {
        val grounds =
            FramePaint.entries.flatMap { paint ->
                listOf(false, true).map { night -> painted(0x4A8A561F, paint = paint, night = night).single() }
            }
        val expected =
            listOf(
                listOf("ff40a165", "ff21543a"),
                listOf("ff347fa0", "ff16506c"),
                listOf("ff2b5297", "ff23427c"),
                listOf("ff7c5da3", "ff543e70"),
                listOf("ffcb7496", "ff723b53"),
                listOf("ff983335", "ff672324"),
                listOf("ff34302b", "ff3a3630"),
                listOf("ff1f8a86", "ff0f5653"),
            )
        assertEquals(expected, grounds.chunked(2))
    }

    private fun rgb(
        red: Int,
        green: Int,
        blue: Int,
    ): Long = 0xFF000000 or (red shl 16 or (green shl 8) or blue).toLong()

    private companion object {
        const val OUTLINE = 0xFF885822
        const val VINE = 0xFFFFF9F2
        const val PETAL = 0xFFF0E4D6
    }
}
