package com.haithamassoli.aywabayan.ui.designsystem

import kotlin.test.Test
import kotlin.test.assertEquals

class ArabicCountTest {
    @Test
    fun theNounAfterACountFollowsItsLastTwoDigits() {
        assertEquals(ArabicCount.NONE, arabicCount(0))
        assertEquals(ArabicCount.ONE, arabicCount(1))
        assertEquals(ArabicCount.TWO, arabicCount(2))
        assertEquals(ArabicCount.FEW, arabicCount(7))
        assertEquals(ArabicCount.FEW, arabicCount(10))
        assertEquals(ArabicCount.MANY, arabicCount(11))
        assertEquals(ArabicCount.MANY, arabicCount(98))
        // Al-Kahf: «١١٠ آيات», Al-Isra: «١١١ آية», Al-Baqarah: «٢٨٦ آية».
        assertEquals(ArabicCount.FEW, arabicCount(110))
        assertEquals(ArabicCount.MANY, arabicCount(111))
        assertEquals(ArabicCount.MANY, arabicCount(286))
    }

    @Test
    fun theHundredsTakeTheirOwnForm() {
        // «١٠٠ موضع», not «١٠٠ موضعًا».
        assertEquals(ArabicCount.OTHER, arabicCount(100))
        assertEquals(ArabicCount.OTHER, arabicCount(101))
        assertEquals(ArabicCount.OTHER, arabicCount(200))
        assertEquals(ArabicCount.FEW, arabicCount(103))
    }
}
