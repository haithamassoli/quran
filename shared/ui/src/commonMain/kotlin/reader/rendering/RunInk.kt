package com.haithamassoli.aywabayan.ui.reader.rendering

/** From where to where the ink of a run reaches, in em from where the run starts on the left. */
internal data class RunInk(
    val left: Float,
    val right: Float,
)

/**
 * The advance and the ink of every word of the page font in [bytes], from its own tables. The platforms tell the ink of
 * a glyph in whole pixels, with some to spare: enough to leave a line a hundredth short of its place. The web reads the
 * same tables (`apps/web/src/reader/tajweed/layout.ts`), so that a page looks the same on both.
 */
internal class GlyphInks(
    bytes: ByteArray,
) {
    private val em: Float

    /**
     * For each glyph from [FIRST_GLYPH] on, in units of the font: its advance, and where its ink starts and ends, both 0
     * without any.
     */
    private val glyphs: List<IntArray>

    init {
        val font = FontTables(bytes)
        em = font.unitsPerEm.toFloat()
        glyphs =
            generateSequence(FIRST_GLYPH) { it + 1 }
                .map(font::glyphOf)
                .takeWhile { it != 0 }
                .map(font::metricsOf)
                .toList()
    }

    /**
     * The ink of [run], its glyphs one advance after the other from the right, as [PageFont.write] sets them. The
     * outlines are those of the plain letters; the colour layers of a few glyphs reach past them, by less than 0.2 em.
     */
    fun of(run: String): RunInk {
        val words = run.map { glyphs[it.code - FIRST_GLYPH] }
        var pen = words.sumOf { (advance) -> advance }
        var left = Int.MAX_VALUE
        var right = Int.MIN_VALUE
        for ((advance, start, end) in words) {
            pen -= advance
            // A few glyphs of the page fonts draw nothing.
            if (start == end) continue
            left = minOf(left, pen + start)
            right = maxOf(right, pen + end)
        }
        // Drawn all the same, the ayah would be missing without a word: the page as printed is shown instead.
        check(left < right) { "A run without ink" }
        return RunInk(left / em, right / em)
    }

    private companion object {
        /** The first word of every page font; the others count up from it. */
        const val FIRST_GLYPH = 0xFC41
    }
}

/** The tables of a TrueType font that say which glyph a character is, how wide it is and where its outline stands. */
@Suppress("MagicNumber") // Where the fields of the tables stand, as the OpenType specification numbers them.
private class FontTables(
    private val bytes: ByteArray,
) {
    private val starts =
        (0 until u16(4)).associate { index ->
            val record = 12 + 16 * index
            bytes.decodeToString(record, record + 4) to i32(record + 8)
        }
    private val glyf = starts.getValue("glyf")
    private val hmtx = starts.getValue("hmtx")
    private val loca = starts.getValue("loca")
    private val longLoca = u16(starts.getValue("head") + 50) == 1
    private val advances = u16(starts.getValue("hhea") + 34)

    // The page fonts have their characters in a format 4 table, for Unicode and for Windows alike.
    private val characters =
        starts.getValue("cmap").let { cmap ->
            (0 until u16(cmap + 2)).map { cmap + i32(cmap + 8 + 8 * it) }.first { u16(it) == 4 }
        }

    val unitsPerEm = u16(starts.getValue("head") + 18)

    /** The glyph of the character [code], 0 for one the font does not have. */
    fun glyphOf(code: Int): Int {
        // Twice the number of the segments: how long each of the four arrays is that describe them.
        val length = u16(characters + 6)
        val end = (0 until length step 2).map { characters + 14 + it }.firstOrNull { code <= u16(it) } ?: return 0
        val start = end + length + 2
        val rangeAt = start + 2 * length
        val delta = u16(start + length)
        val range = u16(rangeAt)
        return when {
            code < u16(start) -> 0
            range == 0 -> (code + delta) and 0xFFFF
            else -> u16(rangeAt + range + 2 * (code - u16(start))).let { if (it == 0) 0 else (it + delta) and 0xFFFF }
        }
    }

    fun metricsOf(glyph: Int): IntArray {
        val advance = u16(hmtx + 4 * minOf(glyph, advances - 1))
        val outline = outlineOf(glyph)
        if (outline == outlineOf(glyph + 1)) return intArrayOf(advance, 0, 0)
        return intArrayOf(advance, u16(outline + 2).toShort().toInt(), u16(outline + 6).toShort().toInt())
    }

    private fun outlineOf(glyph: Int): Int = glyf + if (longLoca) i32(loca + 4 * glyph) else 2 * u16(loca + 2 * glyph)

    private fun u16(at: Int): Int = (bytes[at].toInt() and 0xFF shl 8) or (bytes[at + 1].toInt() and 0xFF)

    private fun i32(at: Int): Int = (u16(at) shl 16) or u16(at + 2)
}
