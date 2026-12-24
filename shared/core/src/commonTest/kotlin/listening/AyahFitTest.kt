package com.haithamassoli.aywabayan.core.listening

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Words as wide as those of the mushaf's font, on the screens the listening mode is used on. */
class AyahFitTest {
    private fun ayah(words: Int) = AyahWords(DoubleArray(words) { 1.2 + it % 4 * 0.4 }, gap = 0.25)

    private val short = ayah(3)
    private val medium = ayah(17)

    /** «آية الدَّين», the longest one. */
    private val longest = ayah(128)

    private val phone = 390.0 to 750.0
    private val tablet = 1180.0 to 776.0
    private val desktop = 1870.0 to 1130.0

    /** Each line may take a pixel more, as text is laid out in whole ones. */
    private fun AyahFit.height() = lines * (size * AYAH_LINE_HEIGHT + 1)

    @Test
    fun atRestTheAyahGrowsWithTheScreenAndStaysWholeOnIt() {
        for (ayah in listOf(short, medium, longest)) {
            val sizes =
                listOf(phone, tablet, desktop).map { (width, height) ->
                    val fit = ayah.atRest(width, height)
                    val clearOfCaption = height - 2 * AyahWords.captionRoom(width, height)
                    assertTrue(
                        fit.height() <= clearOfCaption && fit.width <= width,
                        "$width: ${fit.lines} × ${fit.size}",
                    )
                    fit.size
                }
            assertEquals(sizes.sorted().distinct(), sizes)
        }
    }

    @Test
    fun atRestTheAyahIsLargerThanBesideTheControls() {
        assertTrue(medium.atRest(1180.0, 776.0).size > medium.onStage(530.0, 740.0).size)
        assertTrue(medium.atRest(390.0, 750.0).size > medium.onStage(346.0, 300.0).size)
    }

    @Test
    fun theAyahsAroundItGiveWayBeforeTheTextGetsSmall() {
        assertTrue(short.onStage(346.0, 300.0).neighbours)
        assertFalse(ayah(30).onStage(346.0, 300.0).neighbours)
        assertFalse(short.onStage(346.0, 200.0).neighbours)
    }

    @Test
    fun anAyahTooLongForItsStageKeepsAReadableSizeAndScrolls() {
        val fit = longest.onStage(346.0, 300.0)
        assertTrue(fit.height() > 300)
        assertTrue(fit.size >= 24)
        // The reader's own text size is kept to, as everywhere.
        assertTrue(longest.onStage(346.0, 300.0, scale = 2.0).size >= 48)
    }

    @Test
    fun theLastLineIsNotLeftWithOneWord() {
        // Five words on a line and one below it, unless the lines are evened out: three and three.
        val fit = AyahWords(DoubleArray(6) { 2.0 }, gap = 0.0).atRest(420.0, 290.0)
        assertEquals(2, fit.lines)
        assertTrue(fit.width < fit.size * 2 * 4)
    }

    @Test
    fun aWordIsNeverWiderThanItsLine() {
        // At the largest text sizes of the phone too, where the widest words need the margins or a smaller size.
        for (widest in listOf(6.0, 9.0)) {
            for (scale in listOf(1.0, 2.0, 3.0)) {
                val ayah = AyahWords(doubleArrayOf(widest, 1.0), gap = 0.25)
                for (fit in listOf(ayah.atRest(360.0, 750.0, scale), ayah.onStage(316.0, 300.0, scale))) {
                    assertTrue(fit.size * widest <= fit.width, "$widest × ${fit.size} on ${fit.width}, scale $scale")
                }
            }
        }
    }
}
