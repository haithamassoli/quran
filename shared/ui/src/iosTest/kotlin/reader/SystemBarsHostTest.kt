package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What the reader keeps of the status bar's height while it hides the bar and the device turns. */
class SystemBarsHostTest {
    private val density = Density(1f)
    private val upright = IntSize(834, 1210)
    private val sideways = IntSize(1210, 834)

    private fun SystemBarsHost.frame(
        window: IntSize,
        statusBar: Int,
    ) = follow(window, WindowInsets(top = statusBar), WindowInsets(bottom = 0), density, LayoutDirection.Rtl)

    private val SystemBarsHost.heldTop: Int? get() = heldStatusBars?.getTop(density)

    @Test
    fun anIpadTurnedWithItsBarsHiddenKeepsTheStatusBarsHeight() {
        val host = SystemBarsHost(sameInEveryWindow = true) {}
        host.frame(upright, statusBar = 32)
        host.setVisible(false)
        host.frame(upright, statusBar = 0)
        assertEquals(32, host.heldTop)

        host.frame(sideways, statusBar = 0)
        assertEquals(32, host.heldTop)

        // Coming back, until the safe area has grown to its full height again.
        host.setVisible(true)
        host.frame(sideways, statusBar = 10)
        assertEquals(32, host.heldTop)
        host.frame(sideways, statusBar = 32)
        assertNull(host.heldTop)
    }

    @Test
    fun anIpadWindowResizedWhileItsBarsComeBackDoesNotTakeAPartOfTheirHeight() {
        val host = SystemBarsHost(sameInEveryWindow = true) {}
        host.frame(upright, statusBar = 32)
        host.setVisible(false)
        host.frame(IntSize(1000, 1000), statusBar = 0)
        host.setVisible(true)
        host.frame(IntSize(1000, 1000), statusBar = 10)
        host.frame(sideways, statusBar = 12)
        assertEquals(32, host.heldTop)
        host.frame(sideways, statusBar = 32)
        assertNull(host.heldTop)
    }

    @Test
    fun anIphoneTurnedWithItsBarsHiddenDropsTheHeightOfTheOtherWindow() {
        val host = SystemBarsHost(sameInEveryWindow = false) {}
        host.frame(upright, statusBar = 20)
        host.setVisible(false)
        host.frame(upright, statusBar = 0)
        assertEquals(20, host.heldTop)
        host.frame(sideways, statusBar = 0)
        assertNull(host.heldTop)
    }
}
