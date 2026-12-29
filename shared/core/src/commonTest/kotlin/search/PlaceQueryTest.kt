package com.haithamassoli.aywabayan.core.search

import com.haithamassoli.aywabayan.core.AyahKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PlaceQueryTest {
    private fun ayah(
        surah: Int,
        ayah: Int,
    ) = PlaceQuery.Ayah(checkNotNull(AyahKey.of(surah, ayah)))

    @Test
    fun namesAnAyahAsReadersWriteIt() {
        val spellings =
            listOf(
                "البقرة ٢٥٥",
                "البقره 255",
                "بقرة ٢٥٥",
                "سورة البقرة آية ٢٥٥",
                "البقرة، الآية ٢٥٥",
                "البقرة: ٢٥٥",
                "البقرة-٢٥٥",
                "البقرة - ٢٥٥",
                "البقرة ٢:٢٥٥",
                "٢:٢٥٥",
                "al-Baqarah 255",
                "surah baqarah 2:255",
            )
        for (spelling in spellings) assertEquals(ayah(2, 255), placeOf(spelling), spelling)
        assertEquals(ayah(3, 7), placeOf("آل عمران ٧"))
        assertEquals(ayah(38, 5), placeOf("ص ٥"))
    }

    @Test
    fun namesAPageAJuzAndAHizb() {
        assertEquals(PlaceQuery.Page(50), placeOf("صفحة ٥٠"))
        assertEquals(PlaceQuery.Page(604), placeOf("الصفحة 604"))
        assertEquals(PlaceQuery.Juz(30), placeOf("جزء ٣٠"))
        assertEquals(PlaceQuery.Juz(30), placeOf("جزء عمّ"))
        assertEquals(PlaceQuery.Juz(29), placeOf("الجزء تبارك"))
        assertEquals(PlaceQuery.Hizb(5), placeOf("الحزب ٥"))
    }

    @Test
    fun aPlaceThatDoesNotExistIsText() {
        val others =
            listOf(
                "البقرة ٢٨٧",
                "البقرة ٣:٢٥٥",
                "صفحة ٦٠٥",
                "جزء ٣١",
                "حزب ٦١",
                "جزء من آية",
                "البقرة ٠",
                "صفحة -٥",
                "-2:255",
            )
        for (query in others) assertNull(placeOf(query), query)
    }

    @Test
    fun aNumberAloneOrAPhraseWithOneIsNoPlace() {
        for (query in listOf("٥٠", "", "البقرة", "رحمة ٥", "أصحاب البقرة ٢٥٥", "1234")) {
            assertNull(placeOf(query), query)
        }
    }

    @Test
    fun theSearchFindsThePlaceAlone() {
        val text = SearchableAyah(ayah(2, 255).key, 42, "", "الله لا إله إلا هو الحي القيوم")
        val search = QuranSearch(listOf(text))
        assertEquals(QuranSearchResult(ayahs = listOf(text)), search.search("البقرة ٢٥٥"))
        assertEquals(QuranSearchResult(juz = 30), search.search("جزء عم"))
        assertEquals(QuranSearchResult(page = 50), search.search("صفحة ٥٠"))
    }
}
