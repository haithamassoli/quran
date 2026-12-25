package com.haithamassoli.aywabayan.core.links

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QuranLinkTest {
    private fun ayah(
        surah: Int,
        first: Int,
        last: Int = first,
    ) = LinkPlace.Ayahs(AyahKey(surah, first), last)

    @Test
    fun aPlaceIsReadFromItsAddressAndWrittenTheSameWay() {
        val places =
            mapOf(
                "/surah/2" to LinkPlace.Surah(2),
                "/surah/2/255" to ayah(2, 255),
                "/surah/2/255-257" to ayah(2, 255, 257),
                "/page/50" to LinkPlace.Page(50),
                "/juz/30" to LinkPlace.Juz(30),
                "/hizb/59" to LinkPlace.Hizb(59),
            )
        for ((path, place) in places) {
            assertEquals(QuranLink(place), QuranLink.parse(path), path)
            assertEquals(QuranLink(place), QuranLink.parse("https://quran.assoli.site$path"), path)
            assertEquals("https://quran.assoli.site$path", QuranLink(place).url)
        }
    }

    @Test
    fun theQueryIsReadAndWritten() {
        val full =
            QuranLink(ayah(2, 255), LinkMode.TAFSIR, tafsir = "saadi", word = 3, reciter = "husary")
        val path = "/surah/2/255?mode=tafsir&tafsir=saadi&word=3&reciter=husary"
        assertEquals(path, full.path)
        assertEquals(full, QuranLink.parse(path))
        val irab = QuranLink(ayah(2, 255), tafsir = "@irab")
        assertEquals("/surah/2/255?tafsir=irab", irab.path)
        assertEquals(irab, QuranLink.parse(irab.path))
        assertEquals("mokhtasar", QuranLink.parse("/surah/2/255?tafsir=mokhtasar")?.tafsir)
    }

    @Test
    fun aQueryThatMeansNothingHereLeavesThePlace() {
        val place = QuranLink(LinkPlace.Page(50))
        for (query in listOf(
            "mode=video",
            "tafsir=nobody",
            "reciter=nobody",
            "utm_source=x",
            "mode",
            "&&=",
            "word=2",
        )) {
            assertEquals(place, QuranLink.parse("/page/50?$query"), query)
        }
        val range = QuranLink(ayah(2, 1, 3))
        assertEquals(range, QuranLink.parse("/surah/2/1-3?word=2"), "a word belongs to one ayah")
        assertEquals(QuranLink(ayah(1, 1)), QuranLink.parse("/surah/1/1?word=0"))
        assertEquals(LinkMode.TEXT, QuranLink.parse("/page/50?mode=text&mode=tafsir")?.mode)
    }

    @Test
    fun theFormsOfOlderVersionsStillOpen() {
        val ayah = QuranLink(ayah(2, 255))
        assertEquals(ayah, QuranLink.parse("https://quran.assoli.site/#ayah-2255"))
        assertEquals(ayah, QuranLink.parse("https://quran.assoli.site#ayah-2255"))
        assertEquals(QuranLink(LinkPlace.Page(50)), QuranLink.parse("/#page-50"))
        assertEquals(QuranLink(LinkPlace.Page(50)), QuranLink.parse("/surah/2#page-50"))
        assertEquals(QuranLink(LinkPlace.Surah(36)), QuranLink.parse("https://quran.assoli.site/ar/surah/36"))
    }

    @Test
    fun whatNamesNoPlaceIsNoLink() {
        val addresses =
            listOf(
                "",
                "/",
                "/offline",
                "/surah",
                "/surah/0",
                "/surah/115",
                "/surah/02",
                "/surah/٢",
                "/surah/2/287",
                "/surah/2/5-3",
                "/surah/2/5-5",
                "/surah/2/5-",
                "/surah/2/1-2-3",
                "/surah/2/255/1",
                "/page/605",
                "/juz/31",
                "/hizb/61",
                "/page/99999999999",
                "/#ayah-115001",
                "//evil.example/page/50",
                "https://evil.example/page/50",
                "https://quran.assoli.site.evil.example/page/50",
                "https://quran.assoli.site@evil.example/page/50",
                "javascript:alert(1)",
                "/page/50?" + "x".repeat(1000),
            )
        for (address in addresses) assertNull(QuranLink.parse(address), address)
    }

    @Test
    fun aPlaceKnowsItsPageWithoutThePack() {
        assertEquals(42, ayah(2, 255).page)
        assertEquals(2, LinkPlace.Surah(2).page)
        assertEquals(582, LinkPlace.Juz(30).page)
        assertEquals(591, LinkPlace.Hizb(60).page)
        // Every second hizb begins its juz.
        for (juz in 1..30) assertEquals(LinkPlace.Juz(juz).page, LinkPlace.Hizb(juz * 2 - 1).page, "juz $juz")
        val starts = (1..60).map { LinkPlace.Hizb(it).page }
        assertEquals(starts.sorted().distinct(), starts)
        assertTrue(starts.all(Mushaf::isValidPage))
    }
}
