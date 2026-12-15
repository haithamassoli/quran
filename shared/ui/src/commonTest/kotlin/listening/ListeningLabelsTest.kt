package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.TOTAL_AYAHS
import com.haithamassoli.aywabayan.core.mushaf.JuzEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ListeningLabelsTest {
    @Test
    fun theNounAfterACountFollowsItsLastTwoDigits() {
        assertEquals(ArabicCount.NONE, arabicCount(0))
        assertEquals(ArabicCount.ONE, arabicCount(1))
        assertEquals(ArabicCount.TWO, arabicCount(2))
        assertEquals(ArabicCount.FEW, arabicCount(7))
        assertEquals(ArabicCount.FEW, arabicCount(10))
        assertEquals(ArabicCount.MANY, arabicCount(11))
        assertEquals(ArabicCount.MANY, arabicCount(98))
        assertEquals(ArabicCount.MANY, arabicCount(100))
        // Al-Kahf: «١١٠ آيات», Al-Isra: «١١١ آية».
        assertEquals(ArabicCount.FEW, arabicCount(110))
        assertEquals(ArabicCount.MANY, arabicCount(111))
        assertEquals(ArabicCount.MANY, arabicCount(286))
    }

    @Test
    fun aReciterTileShowsTheFirstLetterOfTheFamilyName() {
        assertEquals("ح", reciterInitial("محمود خليل الحصري"))
        assertEquals("م", reciterInitial("محمد صدّيق المنشاوي"))
        assertEquals("ع", reciterInitial("مشاري راشد العفاسي"))
        assertEquals("ش", reciterInitial("سعود الشريم"))
        assertEquals("ا", reciterInitial("ال"))
    }

    @Test
    fun theJuzIsTheLastOneStartingAtOrBeforeTheAyah() {
        val juzs =
            listOf(
                JuzEntry(16, "", AyahKey(18, 75), 302),
                JuzEntry(15, "", AyahKey(17, 1), 282),
            )
        assertEquals(15, juzOf(AyahKey(18, 10), juzs))
        assertEquals(16, juzOf(AyahKey(18, 75), juzs))
        assertNull(juzOf(AyahKey(1, 1), juzs))
        assertNull(juzOf(AyahKey(18, 10), emptyList()))
    }

    @Test
    fun aVoiceIsOfflineWhenCompleteAndDownloadingOnlyWhileItsDownloadRuns() {
        assertEquals(VoiceSource.Offline, DownloadState(TOTAL_AYAHS).source())
        assertEquals(VoiceSource.Downloading(62), DownloadState(TOTAL_AYAHS * 62 / 100 + 1, active = true).source())
        // Almost done still says it is downloading, never «١٠٠٪» before the last ayah.
        assertEquals(VoiceSource.Downloading(99), DownloadState(TOTAL_AYAHS - 1, active = true).source())
        assertEquals(VoiceSource.Streaming, DownloadState(3000).source())
        assertEquals(VoiceSource.Streaming, DownloadState().source())
    }

    @Test
    fun theSurahListSaysWhereEachSurahWouldGoOn() {
        val current = AyahKey(18, 10)
        val remembered = mapOf(18 to 10, 19 to 23, 20 to 1)
        assertEquals(SurahNote.Now(10), surahNote(18, current, playing = true, remembered))
        assertEquals(SurahNote.StoppedAt(10), surahNote(18, current, playing = false, remembered))
        assertEquals(SurahNote.StoppedAt(23), surahNote(19, current, playing = true, remembered))
        assertEquals(SurahNote.Details, surahNote(20, current, playing = true, remembered))
        assertEquals(SurahNote.Details, surahNote(21, current, playing = true, remembered))
        assertEquals(SurahNote.Details, surahNote(1, AyahKey(1, 1), playing = false, emptyMap()))
    }
}
