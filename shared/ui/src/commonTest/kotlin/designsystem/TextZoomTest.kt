package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.ui.geometry.Offset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class TextZoomTest {
    private val saved = mutableListOf<Float>()

    private fun zoom(scale: Float = 1f) = TextZoom(scale) { saved += it }

    @Test
    fun aStoredSizeIsLaidOutInTheNearestStep() {
        assertEquals(1f, zoom(1.02f).scale)
        assertEquals(1.6f, zoom(1.55f).scale)
        assertEquals(0.8f, zoom(0.1f).scale)
        assertEquals(2.5f, zoom(9f).scale)
    }

    @Test
    fun aPinchLaysTheTextOutOnlyWhenItReachesAnotherStepAndDrawsTheRest() {
        val zoom = zoom()
        zoom.begin(Offset(10f, 20f))

        assertFalse(zoom.pinch(1.04f, Offset(10f, 20f)))
        assertEquals(1f, zoom.scale)
        assertEquals(1.04f, zoom.preview, 0.001f)

        assertTrue(zoom.pinch(1.04f, Offset(10f, 20f)))
        assertEquals(1.1f, zoom.scale)
        assertEquals(1.0816f / 1.1f, zoom.preview, 0.001f)
    }

    @Test
    fun fingersOnTheLineBetweenTwoStepsDoNotLayTheTextOutAgainAndAgain() {
        // Halfway between 1 and 1.1 by ratio, then a hair either side of it.
        assertEquals(1f, steppedFrom(1f, 1.05f))
        assertEquals(1.1f, steppedFrom(1.1f, 1.045f))
        assertEquals(1.1f, steppedFrom(1f, 1.08f))
    }

    @Test
    fun theTextGivesOnlyHalfAStepPastTheEnds() {
        val zoom = zoom(2.5f)
        zoom.begin(Offset.Zero)

        zoom.pinch(3f, Offset.Zero)

        assertEquals(2.5f, zoom.scale)
        assertEquals(1.05f, zoom.preview, 0.001f)
    }

    @Test
    fun aStepFromAButtonIsSavedAtOnceAndStopsAtTheEnds() {
        val zoom = zoom(2.25f)

        assertTrue(zoom.stepBy(1))
        assertFalse(zoom.stepBy(1))
        assertFalse(zoom.canGrow)
        assertTrue(zoom.stepBy(-1))

        assertEquals(listOf(2.5f, 2.25f), saved)
    }

    @Test
    fun aSizeSetElsewhereIsTakenWhileNoPinchIsDrawn() {
        val zoom = zoom()
        zoom.sync(1.4f)
        assertEquals(1.4f, zoom.scale)

        zoom.begin(Offset.Zero)
        zoom.pinch(1.03f, Offset.Zero)
        zoom.sync(2f)

        assertEquals(1.4f, zoom.scale)
    }

    @Test
    fun aSizeSetElsewhereDuringAPinchThatChangesNothingIsTakenWhenItEnds() {
        val zoom = zoom()
        zoom.begin(Offset.Zero)
        zoom.pinch(1.03f, Offset.Zero)
        zoom.sync(2f)

        zoom.interrupt(started = 1f)

        assertEquals(2f, zoom.scale)
        assertEquals(1f, zoom.preview)
        assertEquals(emptyList(), saved)
    }

    @Test
    fun aPinchIsSavedOnceAndOutweighsASizeSetElsewhereMeanwhile() {
        val zoom = zoom()
        zoom.begin(Offset.Zero)
        zoom.pinch(1.3f, Offset.Zero)
        zoom.sync(2f)

        zoom.interrupt(started = 1f)

        assertEquals(1.25f, zoom.scale)
        assertEquals(1f, zoom.preview)
        assertEquals(listOf(1.25f), saved)
    }

    @Test
    fun aSizeSetElsewhereWaitsWhileTheFingersAreDownEvenWithoutAPreview() {
        val zoom = zoom()
        zoom.begin(Offset.Zero)
        // Exactly one step: the preview is 1 while the fingers are still down.
        zoom.pinch(1.1f, Offset.Zero)
        zoom.sync(2f)

        assertEquals(1.1f, zoom.scale)
    }

    @Test
    fun aParagraphInAColumnThatWidensWithItsTextIsExpectedToGrowLess() {
        val growths = mutableListOf<Float>()
        val zoom = zoom().apply { beforeStep = { _, growth -> growths += growth } }
        zoom.begin(Offset.Zero)
        zoom.pinch(1.1f, Offset.Zero)
        assertEquals(1.21f, growths.last(), absoluteTolerance = 0.001f)
        zoom.widthAt = { 640 * it }
        zoom.pinch(1.25f / 1.1f, Offset.Zero)
        assertEquals(1.25f / 1.1f, growths.last(), absoluteTolerance = 0.001f)
    }
}
