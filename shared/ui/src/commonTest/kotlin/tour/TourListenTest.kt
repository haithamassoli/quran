package com.haithamassoli.aywabayan.ui.tour

import kotlin.test.Test
import kotlin.test.assertEquals

internal class TourListenTest {
    @Test
    fun thePositionMovesByOneStep() {
        assertEquals(0.5f, advancePosition(0.25f, 0.25f))
    }

    @Test
    fun thePositionStartsOverAfterTheEnd() {
        assertEquals(0f, advancePosition(0.9f, 1f / 7))
    }

    @Test
    fun thePositionCanReachTheEnd() {
        assertEquals(1f, advancePosition(0.75f, 0.25f))
    }
}
