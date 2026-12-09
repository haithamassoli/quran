package io.github.haithamassoli44.quran.core

import io.github.haithamassoli44.quran.core.text.ArabicNormalizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SurahsTest {
    @Test
    fun hasAllSurahsInMushafOrder() {
        assertEquals(TOTAL_SURAHS, Surahs.all.size)
        assertEquals((1..114).toList(), Surahs.all.map { it.number })
    }

    @Test
    fun ayahCountsSumToTotalAyahs() {
        assertEquals(6236, TOTAL_AYAHS)
        assertEquals(TOTAL_AYAHS, Surahs.all.sumOf { it.ayahCount })
    }

    @Test
    fun everySurahHasAtLeastThreeAyahsAndAtMost286() {
        assertEquals(3, Surahs.all.minOf { it.ayahCount })
        assertEquals(286, Surahs.all.maxOf { it.ayahCount })
        assertEquals(2, Surahs.all.maxBy { it.ayahCount }.number)
    }

    @Test
    fun revelationPlacesFollowTheStandardClassification() {
        val madani = Surahs.all.filter { it.revelationPlace == RevelationPlace.MADINAH }.map { it.number }
        assertEquals(
            listOf(
                2,
                3,
                4,
                5,
                8,
                9,
                13,
                22,
                24,
                33,
                47,
                48,
                49,
                55,
                57,
                58,
                59,
                60,
                61,
                62,
                63,
                64,
                65,
                66,
                76,
                98,
                99,
                110,
            ),
            madani,
        )
        assertEquals(86, Surahs.all.count { it.revelationPlace == RevelationPlace.MAKKAH })
    }

    @Test
    fun wellKnownSurahsHaveTheExpectedMetadata() {
        assertEquals(
            SurahInfo(1, "الفاتحة", "Al-Fatihah", "The Opener", 7, RevelationPlace.MAKKAH),
            Surahs.get(1),
        )
        val expectedAyahCounts =
            mapOf(
                2 to 286,
                9 to 129,
                18 to 110,
                36 to 83,
                55 to 78,
                67 to 30,
                103 to 3,
                108 to 3,
                110 to 3,
                112 to 4,
                114 to 6,
            )
        for ((number, ayahCount) in expectedAyahCounts) {
            assertEquals(ayahCount, Surahs.ayahCount(number), "ayah count of surah $number")
        }
        assertEquals("An-Nas", Surahs.get(114)?.nameTransliterated)
    }

    @Test
    fun namesAreFilledInAndUnique() {
        for (surah in Surahs.all) {
            assertTrue(surah.nameArabic.isNotBlank(), "Arabic name of ${surah.number}")
            assertTrue(surah.nameTransliterated.isNotBlank(), "transliterated name of ${surah.number}")
            assertTrue(surah.nameEnglish.isNotBlank(), "English name of ${surah.number}")
            assertTrue(surah.nameArabic.all { ArabicNormalizer.isArabic(it) || it == ' ' }, surah.nameArabic)
            assertEquals(surah.nameArabic.trim(), surah.nameArabic)
        }
        assertEquals(
            114,
            Surahs.all
                .map { it.nameArabic }
                .toSet()
                .size,
        )
        assertEquals(
            114,
            Surahs.all
                .map { it.nameTransliterated }
                .toSet()
                .size,
        )
    }

    @Test
    fun arabicNamesCarryNoTashkeel() {
        for (surah in Surahs.all) {
            val name = surah.nameArabic
            assertTrue(name.none { it in 'ً'..'ٟ' || it == 'ٰ' || it == 'ـ' }, name)
        }
    }

    @Test
    fun getReturnsNullOutsideTheIndex() {
        assertNotNull(Surahs.get(1))
        assertNotNull(Surahs.get(114))
        assertNull(Surahs.get(0))
        assertNull(Surahs.get(115))
        assertNull(Surahs.get(-3))
        assertNull(Surahs.ayahCount(200))
    }

    @Test
    fun revelationPlaceIdsAreStable() {
        assertEquals("makkah", RevelationPlace.MAKKAH.id)
        assertEquals("madinah", RevelationPlace.MADINAH.id)
    }
}
