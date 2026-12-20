package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableIntStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AutoScrollTest {
    private val scroll = AutoScroll(LazyListState())

    @Test
    fun verticalReadingAndTextPagesOfferPlaybackAndItStartsPaused() {
        assertNull(ReaderPosition(ReadingAnchor(0), vertical = false).autoScroll)
        assertEquals(false, ReaderPosition(ReadingAnchor(0), vertical = true).autoScroll?.playing)
        val text = ReaderPosition(ReadingAnchor(0), vertical = false, textPages = true).autoScroll
        assertEquals(false, text?.playing)
        // Nothing to scroll until the page on screen has its list.
        text?.start()
        assertEquals(false, text?.playing)
    }

    @Test
    fun normalSpeedIsOnePagePerMinuteRegardlessOfFramesAndDensity() {
        assertEquals(1200f, scroll.distance(1200, 20_000_000) * 3000, 0.001f)
        assertEquals(2400f, scroll.distance(2400, 10_000_000) * 6000, 0.001f)
        assertEquals(scroll.distance(1200, 100_000_000), scroll.distance(1200, 5_000_000_000))
    }

    @Test
    fun theNextSessionKeepsThePace() {
        val pace = mutableIntStateOf(AutoScroll.NORMAL)
        ReaderPosition(ReadingAnchor(0), vertical = true, pace).autoScroll?.changeSpeed(faster = true)
        assertEquals(15, ReaderPosition(ReadingAnchor(9), vertical = true, pace).autoScroll?.speed)
    }

    @Test
    fun speedChangesInHalfStepsAndStopsAtBothLimits() {
        scroll.changeSpeed(faster = false)
        assertFalse(scroll.canSlow)
        assertTrue(scroll.canSpeedUp)
        scroll.changeSpeed(faster = false)
        assertEquals(0.5f, scroll.distance(600, 100_000_000), 0.0001f)
        scroll.changeSpeed(faster = true)
        assertEquals(1f, scroll.distance(600, 100_000_000), 0.0001f)
        repeat(10) { scroll.changeSpeed(faster = true) }
        assertEquals(3f, scroll.distance(600, 100_000_000), 0.0001f)
        assertFalse(scroll.canSpeedUp)
        assertTrue(scroll.canSlow)
    }
}
