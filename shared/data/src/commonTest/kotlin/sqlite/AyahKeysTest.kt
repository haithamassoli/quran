package com.haithamassoli.aywabayan.data.sqlite

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AyahKeysTest {
    @Test
    fun aRangeOfAyahsIsARangeOfKeysInsideItsSurah() {
        assertEquals(2_255..2_257, ayahKeys(2, 255..257))
        assertEquals(114_001..114_006, ayahKeys(114, 1..6))
    }

    @Test
    fun anOpenRangeIsClampedToTheSurah() {
        // Without the clamp, ayah 0 would be the key of the previous surah's ayah 1000, and ayah 1000 the next
        // surah's ayah 0.
        assertEquals(2_001..2_999, ayahKeys(2, Int.MIN_VALUE..Int.MAX_VALUE))
        assertEquals(3_001..3_007, ayahKeys(3, -4..7))
        assertEquals(3_990..3_999, ayahKeys(3, 990..1_500))
    }

    @Test
    fun aRangeWithNoPossibleAyahHasNoKeys() {
        assertTrue(ayahKeys(2, 0..0).isEmpty())
        assertTrue(ayahKeys(2, 1_000..1_010).isEmpty())
        assertTrue(ayahKeys(2, IntRange.EMPTY).isEmpty())
    }
}
