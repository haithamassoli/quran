package com.haithamassoli.aywabayan.ui.tour

import kotlin.test.Test
import kotlin.test.assertEquals

internal class TourListenTest {
    @Test
    fun thePositionMovesByOneStepReachesTheEndAndStartsOverPastIt() {
        // progress, step, position after the tick
        val ticks =
            listOf(
                Triple(0.25f, 0.25f, 0.5f),
                Triple(0.75f, 0.25f, 1f),
                Triple(0.9f, 1f / 7, 0f),
            )
        for ((progress, step, expected) in ticks) {
            assertEquals(expected, advancePosition(progress, step), "$progress + $step")
        }
    }
}
