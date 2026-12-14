package com.haithamassoli.aywabayan.core.search

import com.haithamassoli.aywabayan.core.Surahs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SurahSearchTest {
    private fun search(query: String): List<Int> = searchSurahs(query).map { it.number }

    @Test
    fun blankQueryReturnsEverySurah() {
        assertEquals(Surahs.all, searchSurahs(""))
        assertEquals(Surahs.all, searchSurahs("   \t"))
    }

    @Test
    fun findsBySurahNumber() {
        assertEquals(listOf(2), search("2"))
        assertEquals(listOf(114), search("114"))
        assertEquals(listOf(36), search(" 36 "))
        assertEquals(listOf(7), search("007"))
    }

    @Test
    fun findsByArabicIndicNumber() {
        assertEquals(listOf(18), search("١٨"))
        assertEquals(listOf(36), search("۳۶"))
    }

    @Test
    fun numbersOutsideTheIndexFindNothing() {
        assertEquals(emptyList(), search("0"))
        assertEquals(emptyList(), search("115"))
        assertEquals(emptyList(), search("99999"))
    }

    @Test
    fun findsByArabicName() {
        assertEquals(listOf(2), search("البقرة"))
        assertEquals(listOf(36), search("يس"))
        assertEquals(listOf(12), search("يوسف"))
    }

    @Test
    fun arabicSearchIgnoresTashkeelAndSpellingVariants() {
        assertEquals(listOf(2), search("ٱلْبَقَرَة"))
        assertEquals(listOf(2), search("البقره"))
        assertEquals(listOf(14), search("ابراهيم"))
        assertEquals(listOf(112), search("الاخلاص"))
        assertEquals(listOf(87), search("الاعلي"))
        assertEquals(listOf(3), search("ال عمران"))
        assertEquals(listOf(3), search("آل عمران"))
        assertEquals(listOf(55), search("الرحـمٰن"))
    }

    @Test
    fun arabicSearchMatchesPartialNames() {
        assertEquals(listOf(2), search("بقر"))
        assertEquals(listOf(3), search("عمران"))
        // يونس، المؤمنون، المنافقون، الماعون، الكافرون
        assertEquals(listOf(10, 23, 63, 107, 109), search("ون"))
    }

    @Test
    fun arabicSearchAcceptsTheWordSurah() {
        assertEquals(listOf(12), search("سورة يوسف"))
        assertEquals(listOf(18), search("سوره الكهف"))
    }

    @Test
    fun spacingIsOptionalInNamesButSignificantInMeanings() {
        assertEquals(listOf(3), search("سورة آلعمران"))
        assertEquals(listOf(3), search("surah aliimran"))
        assertEquals(listOf(3), search("family of imran"))
        assertEquals(emptyList(), search("familyofimran"))
    }

    @Test
    fun findsByTransliteratedNameIgnoringCaseAndPunctuation() {
        assertEquals(listOf(2), search("Al-Baqarah"))
        assertEquals(listOf(2), search("al baqarah"))
        assertEquals(listOf(2), search("ALBAQARAH"))
        assertEquals(listOf(2), search("baqara"))
        assertEquals(listOf(3), search("ali imran"))
        assertEquals(listOf(3), search("Ali 'Imran"))
        assertEquals(listOf(36), search("yasin"))
        assertEquals(listOf(36), search("ya-sin"))
        assertEquals(listOf(5), search("maidah"))
    }

    @Test
    fun findsByEnglishMeaningIgnoringCase() {
        assertEquals(listOf(2), search("cow"))
        assertEquals(listOf(18), search("THE CAVE"))
        assertEquals(listOf(12), search("joseph"))
        // The Night Journey, The Nightcomer, The Night
        assertEquals(listOf(17, 86, 92), search("the night"))
        assertEquals(listOf(92), search("The Night").filter { Surahs.get(it)?.nameEnglish == "The Night" })
    }

    @Test
    fun latinSearchAcceptsTheWordSurah() {
        assertEquals(listOf(12), search("Surah Yusuf"))
        assertEquals(listOf(67), search("surat al-mulk"))
    }

    @Test
    fun resultsAreInMushafOrder() {
        val result = search("al")
        assertTrue(result.size > 30)
        assertEquals(result.sorted(), result)
    }

    @Test
    fun unknownTextFindsNothing() {
        assertEquals(emptyList(), search("zzzz"))
        assertEquals(emptyList(), search("ههههه"))
        assertEquals(emptyList(), search("2:255"))
    }

    @Test
    fun everySurahIsFoundByEachOfItsNames() {
        for (surah in Surahs.all) {
            assertTrue(surah in searchSurahs(surah.nameArabic), surah.nameArabic)
            assertTrue(surah in searchSurahs(surah.nameTransliterated), surah.nameTransliterated)
            assertTrue(surah in searchSurahs(surah.nameEnglish), surah.nameEnglish)
            assertEquals(listOf(surah), searchSurahs(surah.number.toString()))
        }
    }
}
