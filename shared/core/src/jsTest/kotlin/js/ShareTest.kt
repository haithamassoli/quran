package com.haithamassoli.aywabayan.core.js

import kotlin.test.Test
import kotlin.test.assertEquals

class ShareTest {
    @Test
    fun exportsTheLighterVocalisations() {
        assertEquals("وادخُلي جَنَّتي", partialDiacritics("وَادْخُلِي جَنَّتِي"))
        assertEquals("وادخلي جنّتي", withoutDiacritics("وَادْخُلِي جَنَّتِي"))
    }
}
