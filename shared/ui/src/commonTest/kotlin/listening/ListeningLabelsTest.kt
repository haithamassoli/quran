package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.TOTAL_AYAHS
import com.haithamassoli.aywabayan.core.mushaf.JuzEntry
import com.haithamassoli.aywabayan.core.practice.Reciters
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ListeningLabelsTest {
    @Test
    fun aReciterTileShowsTheFirstLetterOfTheFamilyName() {
        assertEquals("ح", reciterInitial("محمود خليل الحصري"))
        assertEquals("م", reciterInitial("محمد صدّيق المنشاوي"))
        assertEquals("ع", reciterInitial("مشاري راشد العفاسي"))
        assertEquals("ش", reciterInitial("سعود الشريم"))
        assertEquals("ا", reciterInitial("ال"))
        assertEquals("ح", reciterInitial("محمود خليل الحصري (مجوّد)"))
    }

    @Test
    fun everyReciterTileHasALetterOfTheName() {
        for (reciter in Reciters.all) {
            val initial = reciterInitial(reciter.name)
            assertTrue(initial.single().isLetter() && initial in reciter.name, reciter.name)
        }
    }

    @Test
    fun aReciterIsFoundByAnyPartOfTheNameHoweverHamzaIsWritten() {
        assertEquals(Reciters.all, searchReciters("  "))
        assertEquals(listOf("ahmed-al-ajamy"), searchReciters("احمد العجمي").map { it.id })
        assertEquals(listOf("muhammad-ayyoub"), searchReciters("ايوب").map { it.id })
        assertEquals(
            setOf("husary", "husary-muallim", "husary-iza3a", "husary-mujawwad"),
            searchReciters("الحصري").map { it.id }.toSet(),
        )
        assertEquals(emptyList(), searchReciters("لا أحد"))
    }

    @Test
    fun theVoiceChosenWhenTheListOpensLeadsIt() {
        val far = Reciters.all.last()
        val order = reciterOrder(Reciters.all, far)
        assertEquals(far, order.first())
        assertEquals(Reciters.all - far, order.drop(1))
        assertEquals(Reciters.all.take(2), reciterOrder(Reciters.all.take(2), far))
    }

    @Test
    fun aRecitationSizeIsRoughOnPurpose() {
        assertEquals(RecitationSize("600", gigabytes = false), recitationSize(629_145_600))
        assertEquals(RecitationSize("1.6", gigabytes = true), recitationSize(1_752_422_682))
        assertEquals(RecitationSize("2", gigabytes = true), recitationSize(2L * 1024 * 1024 * 1024))
        assertEquals(RecitationSize("1", gigabytes = false), recitationSize(10))
    }

    @Test
    fun downloadsOnTheDeviceComeFirstThenTheChosenVoice() {
        val (a, b, c, d) = Reciters.all
        val order =
            downloadOrder(
                listOf(a, b, c, d),
                chosen = c,
                mapOf(
                    d to DownloadState(count = 3),
                    b to DownloadState(active = true),
                ),
            )
        assertEquals(listOf(b, d, c, a), order)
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
