package com.haithamassoli.aywabayan.core.practice

import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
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
            assertTrue(reciter.downloadBytes > reciter.ayahCount * 15_000L, reciter.id)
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
    fun aPartialVoiceListsItsSurahsInOrderAndSaysWhereItGoesOn() {
        for (reciter in Reciters.all.filterNot { it.complete }) {
            assertEquals(reciter.surahs.distinct().sorted(), reciter.surahs, reciter.id)
            assertTrue(
                reciter.surahs.size in 2..<TOTAL_SURAHS && reciter.surahs.all { it in 1..TOTAL_SURAHS },
                reciter.id,
            )
        }
        val talib = Reciters.require("saleh-talib")
        assertEquals(
            listOf(25, 1, 25, 1),
            listOf(talib.surahAfter(2), talib.surahBefore(2), talib.surahAtOrAfter(2), 1),
        )
        assertEquals(listOf(null, null), listOf(talib.surahAfter(86), talib.surahBefore(1)))
        assertEquals(1, talib.surahAtOrAfter(114))
        assertEquals(6_236, Reciters.require("husary").ayahCount)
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
        val itqan = SurahTiming.Itqan(37, "1.1", "with-fx")
        val itqanUrl = "https://api.cms.itqan.dev/recitations/37/?surah=2&version=1.1"
        assertEquals("$itqanUrl&quality=with-fx", itqan.url(2))
        assertEquals(itqanUrl, itqan.copy(quality = null).url(2))
        assertFailsWith<IllegalArgumentException> { surahUrl(padded, 115) }
    }

    @Test
    fun aSurahThatOnlyTheFormerApiOfMp3QuranTimesIsStillAskedThere() {
        val abkar = Reciters.require("idrees-abkar").audio as RecitationAudio.PerSurah
        val former = "https://www.mp3quran.net/api/v3/ayat_timing?read=12&surah="
        assertEquals(former + 33, timingUrl(abkar, 33))
        val present = "https://api.mp3quran.net/v4/recitations/idrees-abkar/r1/surahs/2/ayah-timings"
        assertEquals(present, timingUrl(abkar, 2))
        assertEquals(former + 2, (abkar.timing as SurahTiming.Mp3Quran).formerUrl(2))
    }

    @Test
    fun aVoiceOfAnotherRiwayaSaysSoInItsTag() {
        for (reciter in Reciters.all) {
            val recording = reciter.recording.orEmpty()
            assertEquals(reciter.riwaya != Riwaya.HAFS, "رواية" in recording || "قراءة" in recording, reciter.id)
            assertTrue(recording.startsWith(reciter.riwaya.recording.orEmpty()), reciter.id)
        }
    }

    @Test
    fun aSurahAVoiceLacksIsHeardFromThePersonInTheSameRiwayaOrInHafs() {
        fun heard(voice: Reciter) = Reciters.forSurah(2, voice).id
        assertEquals("minshawi", heard(Reciters.require("minshawi-second").copy(partial = listOf(1))))
        // A whole Warsh is taken before the same person's Hafs.
        val warsh = Reciters.require("husary-warsh")
        assertEquals("husary-warsh", heard(warsh.copy(id = "part", partial = listOf(1))))
        // Ahmad Deeban has the whole mushaf in Hafs, and only short surahs in the riwaya of ad-Duri of al-Kisai.
        assertEquals("ahmad-deeban", heard(Reciters.require("ahmad-deeban-duri-kisai")))
        // Okasha Kameny is whole in the riwaya of al-Bazzi alone, which is neither the one chosen nor the mushaf's.
        assertEquals("husary", heard(Reciters.require("okasha-kameny-duri-kisai")))
    }

    @Test
    fun theAyahsOfTheOtherCountsAreMovedToTheCountOfTheMushaf() {
        val totals =
            mapOf(AyahNumbering.MADANI_FIRST to 6_217, AyahNumbering.SUSI to 6_218, AyahNumbering.MAKKI to 6_220)
        for ((numbering, total) in totals) {
            val opened = (1..TOTAL_SURAHS).map { numbering.mushafAyahs(it) }
            assertEquals(total, opened.sumOf { it.size }, numbering.name)
            for (ayahs in opened.map { it.filterNotNull() }) assertEquals(ayahs.distinct().sorted(), ayahs)
        }
        // The Meccan count has the basmala of al-Fatihah, and the Madinan one does not.
        assertEquals(1, AyahNumbering.MAKKI.mushafAyahs(1).first())
        assertEquals(2, AyahNumbering.MADANI_FIRST.mushafAyahs(1).first())
        // «قد جاءنا نذير» is where as-Susi's count leaves the Madinan one.
        assertEquals(listOf(9, null, 10), AyahNumbering.SUSI.mushafAyahs(67).slice(8..10))
        assertEquals((1..30).toList(), AyahNumbering.MADANI_FIRST.mushafAyahs(67))
    }

    @Test
    fun theAyahsOfWarshAreMovedToTheCountOfTheMushaf() {
        val warsh = (1..TOTAL_SURAHS).map { AyahNumbering.WARSH.mushafAyahs(it) }
        assertEquals(6_214, warsh.sumOf { it.size })
        // No ayah of the mushaf is opened twice or out of order.
        for (opened in warsh.map { it.filterNotNull() }) assertEquals(opened.distinct().sorted(), opened)
        // The basmala is not counted, and «غير المغضوب عليهم» is an ayah.
        assertEquals(listOf(2, 3, 4, 5, 6, 7, null), warsh[0])
        // «الم» and «ذلك الكتاب» are one ayah.
        assertEquals(listOf(1, 3, 4), warsh[1].take(3))
        // «إنا أعطيناك الكوثر» and its surah are counted alike.
        assertEquals(listOf(1, 2, 3), warsh[107])
        // «كاظمين» ends an ayah of Ghafir in Warsh: the counts are one apart before it and agree after it.
        assertEquals(listOf(18, null, 19, 20), warsh[39].slice(16..19))
        assertEquals((1..286).toList(), AyahNumbering.HAFS.mushafAyahs(2))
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
        // A source's impossible times: an end that is not after the last start, and a start before the file's.
        assertEquals(listOf(AyahSpan(0, 900), AyahSpan(900, null)), ayahSpans(listOf(-5, 900), start = -9, end = 900))
        // Three ayahs from one moment: heard as one, not two of them for no time at all.
        val shared = listOf(AyahSpan(0, 6_481)) + List(3) { AyahSpan(6_481, 10_541) }
        assertEquals(shared, ayahSpans(listOf(900, 6_481, 6_481, 6_481), start = null, end = 10_541))
        assertFailsWith<IllegalArgumentException> { ayahSpans(listOf(2, 1), null, null) }
    }
}
