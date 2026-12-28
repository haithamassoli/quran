package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.input.key.Key
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

@OptIn(ExperimentalCoroutinesApi::class)
class PageKeysTest {
    @Test
    fun theArrowsPointAtThePageTheyTurnTo() {
        // The mushaf opens from the right: its next page is on the left.
        assertEquals(PageKey.NEXT, pageKey(Key.DirectionLeft))
        assertEquals(PageKey.PREVIOUS, pageKey(Key.DirectionRight))
    }

    @Test
    fun theSpaceBarGoesOnAndBackWithShift() {
        assertEquals(PageKey.SCREEN_DOWN, pageKey(Key.Spacebar))
        assertEquals(PageKey.SCREEN_UP, pageKey(Key.Spacebar, shift = true))
    }

    @Test
    fun anArrowReportedTwiceAtOnceIsOnePressAndAHeldOneRepeats() {
        val time = TestTimeSource()
        val presses = KeyPresses(time)
        assertTrue(presses.isNew(Key.DirectionLeft))
        time += 12.milliseconds
        assertFalse(presses.isNew(Key.DirectionLeft))
        assertTrue(presses.isNew(Key.DirectionRight), "another key")
        time += 33.milliseconds
        assertTrue(presses.isNew(Key.DirectionRight), "held down")
    }

    @Test
    fun atTheEndOfAPageOfTextTheNextOneFollows() =
        runTest {
            listOf(PageKey.DOWN, PageKey.SCREEN_DOWN).forEach { key ->
                val opened = mutableListOf<Int>()
                val anchor = ReadingAnchor(page = 49)
                val position =
                    ReaderPosition(anchor, vertical = false, textPages = true, onJump = { opened += it.page })
                // Laid out nowhere, so it has nothing left to scroll.
                position.textPage.list = LazyListState()
                backgroundScope.launch { position.press(key, covered = 0f) }
                runCurrent()
                assertEquals(listOf(50), opened, "$key")
            }
        }

    @Test
    fun otherKeysAreLeftAlone() {
        listOf(Key.Tab, Key.Enter, Key.Escape, Key.A, Key.VolumeDown).forEach { assertNull(pageKey(it), "$it") }
    }
}
