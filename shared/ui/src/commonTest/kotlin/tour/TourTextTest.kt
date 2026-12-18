package com.haithamassoli.aywabayan.ui.tour

import kotlin.test.Test
import kotlin.test.assertEquals

internal class TourTextTest {
    // Exact equality also rules out the ornate brackets, and the no-break space keeps the number from wrapping onto
    // a line of its own.
    @Test
    fun theAyahNumberFollowsTheTextWithoutBracketsAndCannotWrapAlone() {
        assertEquals("الحمد لله رب العالمين\u00A0٢", withAyahNumber("الحمد لله رب العالمين", 2))
    }
}
