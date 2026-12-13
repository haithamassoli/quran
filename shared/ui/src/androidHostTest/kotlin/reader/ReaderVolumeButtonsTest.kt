package com.haithamassoli.aywabayan.ui.reader

import android.view.KeyEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReaderVolumeButtonsTest {
    private val buttons = ReaderVolumeButtons()
    private val up = KeyEvent.KEYCODE_VOLUME_UP
    private val down = KeyEvent.KEYCODE_VOLUME_DOWN

    @Test
    fun eachPressStepsOnceAndOwnsTheReleaseEvenIfTheReaderCloses() {
        val steps = mutableListOf<Boolean>()
        buttons.onPress = { steps.add(it) }
        assertTrue(buttons.dispatch(up, KeyEvent.ACTION_DOWN, 0))
        assertTrue(buttons.dispatch(up, KeyEvent.ACTION_DOWN, 1))
        assertTrue(buttons.dispatch(up, KeyEvent.ACTION_UP, 0))
        assertTrue(buttons.dispatch(down, KeyEvent.ACTION_DOWN, 0))
        buttons.onPress = null
        assertTrue(buttons.dispatch(down, KeyEvent.ACTION_UP, 0))
        assertEquals(listOf(true, false), steps)
    }

    @Test
    fun aPressThatStartedOutsideTheReaderStaysWithTheSystem() {
        assertFalse(buttons.dispatch(up, KeyEvent.ACTION_DOWN, 0))
        buttons.onPress = { error("Unexpected step") }
        assertFalse(buttons.dispatch(up, KeyEvent.ACTION_DOWN, 1))
        assertFalse(buttons.dispatch(up, KeyEvent.ACTION_UP, 0))
        assertFalse(buttons.dispatch(KeyEvent.KEYCODE_VOLUME_MUTE, KeyEvent.ACTION_DOWN, 0))
    }
}
