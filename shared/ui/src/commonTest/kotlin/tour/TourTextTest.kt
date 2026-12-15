package com.haithamassoli.aywabayan.ui.tour

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

internal class TourTextTest {
    @Test
    fun theAyahNumberFollowsTheTextWithoutBrackets() {
        val text = withAyahNumber("الحمد لله رب العالمين", 2)

        assertEquals("الحمد لله رب العالمين ٢", text)
        assertFalse('﴿' in text || '﴾' in text)
    }

    @Test
    fun theAyahNumberCannotWrapOntoALineAlone() {
        val text = withAyahNumber("مالك يوم الدين", 4)

        assertEquals(' ', text[text.lastIndexOf('٤') - 1])
    }
}
