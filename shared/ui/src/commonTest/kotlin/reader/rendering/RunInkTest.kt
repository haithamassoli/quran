package com.haithamassoli.aywabayan.ui.reader.rendering

import com.haithamassoli.aywabayan.ui.testing.boxFont
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails

internal class RunInkTest {
    private val inks = GlyphInks(boxFont())

    /** Fitted by its advances, a run let the top of its first kaf stand over the number of the ayah before it. */
    @Test
    fun theInkOfARunIsNotItsAdvances() {
        assertEquals(RunInk(left = 0f, right = 1.2f), inks.of("\uFC43\uFC42"), "past the start of the run")
        assertEquals(RunInk(left = 0.1f, right = 1f), inks.of("\uFC42\uFC43"), "inside the end of the run")
    }

    /** The table of the outlines gives such a glyph the place of the next one, whose ink is not its own. */
    @Test
    fun aGlyphThatDrawsNothingHasNoInk() {
        assertEquals(RunInk(left = 0f, right = 0.5f), inks.of("\uFC44\uFC42"))
        assertFails("a run without ink has no place to be fitted to") { inks.of("\uFC44") }
    }
}
