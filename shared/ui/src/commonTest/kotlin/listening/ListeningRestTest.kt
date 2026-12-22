package com.haithamassoli.aywabayan.ui.listening

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ListeningRestTest {
    @Test
    fun theScreenRestsOnlyAfterTheReaderHasLeftItAlone() =
        runTest {
            val rest = SceneRest()
            backgroundScope.launch { rest.watch({ 1_000 }) }
            advanceTimeBy(900)
            // A touch just before the end starts the wait over.
            rest.touch(held = true)
            rest.touch(held = false)
            advanceTimeBy(900)
            assertFalse(rest.resting)
            advanceTimeBy(200)
            assertTrue(rest.resting)
            rest.wake()
            assertFalse(rest.resting)
            advanceTimeBy(1_100)
            assertTrue(rest.resting)
        }

    @Test
    fun aFingerHoldingAControlKeepsItThere() =
        runTest {
            val rest = SceneRest()
            // Pressed before the recitation started, and the focus moves while it is down.
            rest.touch(held = true)
            backgroundScope.launch { rest.watch({ 1_000 }) }
            runCurrent()
            rest.focus(true)
            advanceTimeBy(60_000)
            assertFalse(rest.resting)
            rest.touch(held = false)
            advanceTimeBy(1_100)
            assertTrue(rest.resting)
        }

    @Test
    fun aControlWithTheKeyboardsFocusStaysInSight() =
        runTest {
            val rest = SceneRest()
            backgroundScope.launch { rest.watch({ 1_000 }) }
            runCurrent()
            rest.focus(true)
            advanceTimeBy(60_000)
            assertFalse(rest.resting)
            // The finger takes over from the keyboard, wherever the focus was left.
            rest.touch(held = true)
            rest.touch(held = false)
            advanceTimeBy(1_100)
            assertTrue(rest.resting)
        }

    @Test
    fun aScreenReaderKeepsTheControlsAndBringsThemBackWheneverItStarts() =
        runTest {
            var spoken = false
            val rest = SceneRest()
            backgroundScope.launch { rest.watch({ 1_000 }, needed = { spoken }) }
            advanceTimeBy(500)
            spoken = true
            advanceTimeBy(60_000)
            assertFalse(rest.resting)
            spoken = false
            advanceTimeBy(1_100)
            assertTrue(rest.resting)
            // Nothing was touched: only the reader's voice asks for them.
            spoken = true
            advanceTimeBy(1_100)
            assertFalse(rest.resting)
        }
}
