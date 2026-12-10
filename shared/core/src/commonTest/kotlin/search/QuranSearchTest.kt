package com.haithamassoli.aywabayan.core.search

import com.haithamassoli.aywabayan.core.AyahKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QuranSearchTest {
    // A few ayahs, given out of order, with the spellings the search has to see through.
    private val search =
        QuranSearch(
            listOf(
                ayah(2, 157, page = 24, plain = "أولئك عليهم صلوات من ربهم ورحمة وأولئك هم المهتدون"),
                ayah(1, 3, page = 1, plain = "الرحمن الرحيم"),
                ayah(2, 255, page = 42, plain = "الله لا إله إلا هو الحي القيوم"),
                ayah(20, 5, page = 312, plain = "الرحمن على العرش استوى"),
            ),
        )

    private fun ayahKeys(query: String): List<String> = search.search(query).ayahs.map { it.key.toString() }

    @Test
    fun blankQueryFindsNothing() {
        assertTrue(search.search("").isEmpty)
        assertTrue(search.search("  ").isEmpty)
    }

    @Test
    fun aQueryThatNamesNoSurahFindsNoSurahs() {
        // searchSurahs answers these with every surah; the reader's search shows none.
        assertTrue(search.search("سورة").isEmpty)
        assertTrue(search.search("surah").isEmpty)
        assertTrue(search.search("ًٌٍ").isEmpty)
    }

    @Test
    fun readsAPageNumberFromTheQueryItself() {
        assertEquals(50, QuranSearch.pageNumberOf(" ٥٠ "))
        assertEquals(604, QuranSearch.pageNumberOf("604"))
        assertNull(QuranSearch.pageNumberOf("605"))
        assertNull(QuranSearch.pageNumberOf("2:255"))
        assertNull(QuranSearch.pageNumberOf("رحمة"))
    }

    @Test
    fun findsAyahsByTextInMushafOrder() {
        assertEquals(listOf("1:3", "20:5"), ayahKeys("الرحمن"))
    }

    @Test
    fun matchesWithoutTashkeelAndSpellingVariants() {
        // Teh marbuta and heh, hamza on alef and bare alef, tashkeel typed or not.
        assertEquals(listOf("2:157"), ayahKeys("رحمه"))
        assertEquals(listOf("2:157"), ayahKeys("رَحْمَةٌ"))
        assertEquals(listOf("2:255"), ayahKeys("لا اله الا هو"))
        assertEquals(listOf("20:5"), ayahKeys("علي العرش"))
    }

    @Test
    fun matchesPartsOfWords() {
        assertEquals(listOf("1:3", "2:157", "20:5"), ayahKeys("رحم"))
    }

    @Test
    fun latinTextFindsSurahsButNoAyahs() {
        val result = search.search("baqara")

        assertEquals(listOf(2), result.surahs.map { it.number })
        assertEquals(emptyList(), result.ayahs)
    }

    @Test
    fun englishMeaningFindsSurahs() {
        assertEquals(listOf(2), search.search("the cow").surahs.map { it.number })
    }

    @Test
    fun arabicTextFindsSurahNamesAndAyahs() {
        val result = search.search("الرحمن")

        assertEquals(listOf(55), result.surahs.map { it.number })
        assertEquals(listOf("1:3", "20:5"), result.ayahs.map { it.key.toString() })
    }

    @Test
    fun aNumberNamesThePageSurahJuzAndHizb() {
        val result = search.search("2")

        assertEquals(2, result.page)
        assertEquals(listOf(2), result.surahs.map { it.number })
        assertEquals(2, result.juz)
        assertEquals(2, result.hizb)
        assertEquals(emptyList(), result.ayahs)
    }

    @Test
    fun aNumberNamesOnlyWhatExists() {
        val forty = search.search("٤٠")
        assertEquals(40, forty.page)
        assertEquals(listOf(40), forty.surahs.map { it.number })
        assertNull(forty.juz)
        assertEquals(40, forty.hizb)

        val big = search.search("500")
        assertEquals(500, big.page)
        assertEquals(emptyList(), big.surahs)
        assertNull(big.hizb)

        assertTrue(search.search("605").isEmpty)
        assertTrue(search.search("0").isEmpty)
    }

    @Test
    fun anAyahReferenceNamesThatAyah() {
        assertEquals(listOf("2:255"), ayahKeys("2:255"))
        assertEquals(listOf("2:255"), ayahKeys("٢:٢٥٥"))
        // Exists, but is not among the indexed ayahs; and 2:300 does not exist at all.
        assertEquals(emptyList(), ayahKeys("2:256"))
        assertEquals(emptyList(), ayahKeys("2:300"))
    }

    private fun ayah(
        surah: Int,
        ayah: Int,
        page: Int,
        plain: String,
    ) = SearchableAyah(AyahKey(surah, ayah), page, text = plain, plainText = plain)
}
