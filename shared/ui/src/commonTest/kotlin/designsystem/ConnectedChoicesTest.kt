package com.haithamassoli.aywabayan.ui.designsystem

import com.haithamassoli.aywabayan.ui.designsystem.components.sharesOf
import kotlin.test.Test
import kotlin.test.assertEquals

class ConnectedChoicesTest {
    @Test
    fun `a choice is wider than the others only for a word that would break`() {
        assertEquals(listOf(100, 100, 100), sharesOf(300, listOf(90, 40, 60)))
        assertEquals(listOf(120, 90, 90), sharesOf(300, listOf(120, 40, 60)))
        // No room for the words of all: none of them is squeezed out.
        assertEquals(listOf(100, 100, 100), sharesOf(300, listOf(200, 90, 90)))
        assertEquals(listOf(0, 0, 0), sharesOf(0, listOf(200, 90, 90)))
    }
}
