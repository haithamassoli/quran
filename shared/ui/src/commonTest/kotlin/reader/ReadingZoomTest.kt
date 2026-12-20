package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.ui.geometry.Offset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ReadingZoomTest {
    private val saved = mutableListOf<Float>()

    private fun zoom(remembered: Float? = null) =
        ReadingZoom(remembered) { saved += it }.apply { spotAt = { PageSpot(page = 41, fraction = 0.5f) } }

    @Test
    fun theTextOpensOnlyOnceTheSpreadPassesTheThresholdAndThenAtTheRememberedSize() {
        val zoom = zoom(remembered = 1.8f)
        zoom.begin(Offset(0f, 300f))

        // The printed page only grows under the fingers until then.
        assertFalse(zoom.pinch(1.1f, Offset(0f, 300f)))
        assertNull(zoom.scale)
        assertEquals(1.1f, zoom.preview, 0.001f)

        assertTrue(zoom.pinch(1.1f, Offset(0f, 300f)))
        assertEquals(1.8f, zoom.scale)
        assertEquals(1f, zoom.preview)
        assertEquals(41, zoom.entryPage)
        assertEquals(ReflowAnchor(fraction = 0.5f, y = 300f, page = 41), zoom.anchor)
    }

    @Test
    fun theSpreadThatOpensTheTextGoesOnGrowingItFromItsSize() {
        val zoom = zoom()
        // Laid out, the text would measure the fingers before it scrolled to where they opened it.
        zoom.anchorAt = { ReflowAnchor(fraction = 0.1f, y = 0f) }
        zoom.begin(Offset.Zero)
        zoom.pinch(1.2f, Offset.Zero)
        assertEquals(ReadingZoom.DEFAULT_REFLOW, zoom.scale)

        zoom.pinch(1.3f, Offset.Zero)

        // 1.25 × 1.3 is about 1.6.
        assertEquals(1.6f, zoom.scale)
        // The text was not laid out yet to say where the fingers are in it: they keep the point they opened it at.
        assertEquals(ReflowAnchor(fraction = 0.5f, y = 0f, page = 41), zoom.anchor)
    }

    @Test
    fun pinchingBelowTheSmallestSizeGivesThePageBackAndSpreadingAgainBringsTheTextBack() {
        val zoom = zoom(remembered = 1.1f)
        zoom.begin(Offset.Zero)
        zoom.pinch(1.2f, Offset.Zero)
        assertEquals(1.1f, zoom.scale)

        // Fingers resting between the two thresholds switch nothing.
        assertFalse(zoom.pinch(0.95f, Offset.Zero))
        assertEquals(1.1f, zoom.scale)

        assertTrue(zoom.pinch(0.9f, Offset.Zero))
        assertNull(zoom.scale)

        assertFalse(zoom.pinch(1.1f, Offset.Zero))
        assertNull(zoom.scale)
        assertTrue(zoom.pinch(1.2f, Offset.Zero))
        assertEquals(1.1f, zoom.scale)
    }

    @Test
    fun theSizeIsSavedOncePerPinchAndOnlyWhenItChanged() {
        val zoom = zoom(remembered = 1.25f)
        zoom.begin(Offset.Zero)
        zoom.pinch(1.2f, Offset.Zero)
        zoom.end()
        assertEquals(emptyList(), saved)

        zoom.begin(Offset.Zero)
        zoom.pinch(1.3f, Offset.Zero)
        zoom.pinch(1.1f, Offset.Zero)
        zoom.end()
        assertEquals(listOf(zoom.scale!!), saved)
        assertEquals(zoom.scale, zoom.remembered)

        // Back to the page: the size the text had is still the one the next spread opens.
        zoom.begin(Offset.Zero)
        zoom.pinch(0.3f, Offset.Zero)
        zoom.end()
        assertNull(zoom.scale)
        assertEquals(1, saved.size)
    }

    @Test
    fun accessibilityStepsOpenTheTextAndGiveThePageBackFromTheSmallestSize() {
        val zoom = zoom(remembered = 1.1f)

        assertFalse(zoom.stepBy(-1, page = 3))
        assertTrue(zoom.stepBy(1, page = 3))
        assertEquals(1.1f, zoom.scale)
        assertEquals(3, zoom.entryPage)

        assertTrue(zoom.stepBy(1, page = 3))
        assertEquals(1.25f, zoom.scale)
        assertEquals(listOf(1.25f), saved)

        zoom.stepBy(-1, page = 3)
        assertTrue(zoom.stepBy(-1, page = 3))
        assertNull(zoom.scale)
    }

    @Test
    fun theViewTheTextReplacedComesBackUnlessThePageWasTurned() {
        val list = ReadingAnchor(page = 40, first = 39, offset = 812)
        val zoom = zoom()
        zoom.begin(Offset.Zero)
        zoom.pinch(1.2f, Offset.Zero)

        assertEquals(ReadingAnchor(41), zoom.handOff(list))
        zoom.exit()
        assertEquals(ReadingAnchor(42), zoom.handOff(ReadingAnchor(42)))

        zoom.begin(Offset.Zero)
        zoom.pinch(1.2f, Offset.Zero)
        assertEquals(ReadingAnchor(41), zoom.handOff(list))
        zoom.exit()
        // The list showed the end of page 40 above page 41, where the fingers were.
        assertEquals(list, zoom.handOff(ReadingAnchor(41)))
    }

    @Test
    fun aStoredSizeIsOneOfTheTextsSteps() {
        assertEquals(ReadingZoom.DEFAULT_REFLOW, zoom().remembered)
        assertEquals(1.1f, zoom(remembered = 0.8f).remembered)
        assertEquals(2.5f, zoom(remembered = 9f).remembered)
    }
}
