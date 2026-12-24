package com.haithamassoli.aywabayan.core.practice

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ReciterTest {
    @Test
    fun theFirstSixVoicesKeepTheirIdsAndRecordingsForSavedChoicesAndDownloads() {
        val first = Reciters.all.take(6).associate { it.id to (it.audio as RecitationAudio.PerAyah).directory }
        assertEquals(
            mapOf(
                "husary" to "Husary_128kbps",
                "minshawi" to "Minshawy_Murattal_128kbps",
                "alafasy" to "Alafasy_128kbps",
                "abdulbasit" to "Abdul_Basit_Murattal_64kbps",
                "sudais" to "Abdurrahmaan_As-Sudais_64kbps",
                "shuraym" to "Saood_ash-Shuraym_128kbps",
            ),
            first,
        )
    }

    @Test
    fun everyVoiceHasItsOwnIdNameAndAddressThatCanNameAFolder() {
        val all = Reciters.all
        assertEquals(all.size, all.map { it.id }.distinct().size)
        assertEquals(all.size, all.map { it.name }.distinct().size)
        assertEquals(all.size, all.map { it.audio }.distinct().size)
        for (reciter in all) {
            assertTrue(Regex("[a-z0-9]+(-[a-z0-9]+)*").matches(reciter.id), reciter.id)
            assertTrue(reciter.id != "recent" && reciter.id != "timing", reciter.id)
            assertTrue(reciter.downloadBytes > 100_000_000, reciter.id)
            val audio = reciter.audio
            if (audio is RecitationAudio.PerSurah) {
                assertTrue(audio.url.startsWith("https://") && "{surah" in audio.url, reciter.id)
            }
        }
    }

    @Test
    fun aRecordingIsToldApartFromThePlainOneOfTheSamePerson() {
        val mujawwad = Reciters.require("husary-mujawwad")
        assertEquals("محمود خليل الحصري", mujawwad.person)
        assertEquals("مجوّد", mujawwad.recording)
        assertEquals("محمود خليل الحصري (مجوّد)", mujawwad.name)
        assertEquals("محمود خليل الحصري", Reciters.require("husary").name)
        // A note left in the name would show in brackets instead of as a tag.
        for (reciter in Reciters.all) assertTrue('(' !in reciter.person, reciter.id)
    }

    @Test
    fun recordingsOnlyUseKnownDirectoriesAndRealVerses() {
        for (reciter in Reciters.all.filter { it.audio is RecitationAudio.PerAyah }) {
            assertTrue(recitationUrl(reciter.id, 2, 5).endsWith("/002005.mp3"))
            assertTrue(recitationUrl(reciter.id, 114, 6).endsWith("/114006.mp3"))
        }
        assertFailsWith<IllegalArgumentException> { recitationUrl("husary", 114, 7) }
        assertFailsWith<NoSuchElementException> { recitationUrl("../", 2, 5) }
        val surah = Reciters.all.first { it.audio is RecitationAudio.PerSurah }
        assertFailsWith<IllegalArgumentException> { recitationUrl(surah.id, 2, 5) }
    }

    @Test
    fun aSurahFileAndItsTimingsAreFoundByNumber() {
        val padded = RecitationAudio.PerSurah("https://example.org/{surah3}.mp3", SurahTiming.Wahy(17))
        val plain = RecitationAudio.PerSurah("https://example.org/{surah}.mp3", SurahTiming.QuranCom(1))
        assertEquals("https://example.org/009.mp3", surahUrl(padded, 9))
        assertEquals("https://example.org/9.mp3", surahUrl(plain, 9))
        assertEquals("https://web.wahy.net/api/verse-timing/17/114", timingUrl(padded, 114))
        assertEquals("https://web.wahy.net/api/timing/1/2", timingUrl(plain, 2))
        assertFailsWith<IllegalArgumentException> { surahUrl(padded, 115) }
    }

    @Test
    fun eachAyahRunsToTheNextAndTheFirstKeepsTheOpeningUnlessItIsSkipped() {
        assertEquals(
            listOf(AyahSpan(0, 5_003), AyahSpan(5_003, 8_577), AyahSpan(8_577, null)),
            ayahSpans(listOf(10, 5_003, 8_577), start = null, end = null),
        )
        assertEquals(
            listOf(AyahSpan(5_000, 16_838), AyahSpan(16_838, 37_136)),
            ayahSpans(listOf(10_700, 16_838), start = 5_000, end = 37_136),
        )
        assertFailsWith<IllegalArgumentException> { ayahSpans(listOf(2, 1), null, null) }
    }
}
