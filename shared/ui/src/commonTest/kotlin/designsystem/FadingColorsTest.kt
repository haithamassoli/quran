package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.animation.core.tween
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class FadingColorsTest {
    private val clock = BroadcastFrameClock()
    private var now = 0L

    private fun TestScope.frame(millis: Int) {
        runCurrent()
        now += millis * 1_000_000L
        clock.sendFrame(now)
        runCurrent()
    }

    private fun CoroutineScope.settle(
        colors: FadingColors<Int>,
        targets: Map<Int, Color>,
    ) = launch(clock) { colors.settle(targets, tween(100)) }

    @Test
    fun startsWithItsColoursInPlace() {
        assertEquals(Color.Red, FadingColors(mapOf(1 to Color.Red))[1])
    }

    @Test
    fun aNewColourFadesInWhileARemovedOneFadesOutAndIsForgotten() =
        runTest {
            val colors = FadingColors(mapOf(1 to Color.Red))
            val change = settle(colors, mapOf(2 to Color.Blue))
            frame(0)
            frame(50)
            assertTrue(colors[1]!!.alpha in 0.1f..0.9f)
            assertTrue(colors[2]!!.alpha in 0.1f..0.9f)
            repeat(3) { frame(100) }
            assertTrue(change.isCompleted)
            assertNull(colors[1])
            assertEquals(1f, colors[2]!!.alpha)
        }

    @Test
    fun aChangeTakesOverFromTheOneBeforeIt() =
        runTest {
            val colors = FadingColors(mapOf(1 to Color.Red))
            val leaving = settle(colors, emptyMap())
            frame(0)
            frame(50)
            leaving.cancel()
            val halfway = colors[1]!!.alpha
            settle(colors, mapOf(1 to Color.Red))
            frame(0)
            assertTrue(colors[1]!!.alpha >= halfway - 0.01f)
            repeat(3) { frame(100) }
            assertEquals(1f, colors[1]!!.alpha)
        }
}
