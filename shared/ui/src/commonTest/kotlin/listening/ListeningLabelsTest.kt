package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.listening.Excerpts
import com.haithamassoli.aywabayan.core.mushaf.JuzEntry
import com.haithamassoli.aywabayan.core.practice.Reciters
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ListeningLabelsTest {
    @Test
    fun aReciterIsFoundByAnyPartOfTheNameHoweverHamzaIsWritten() {
        assertEquals(Reciters.all, searchReciters("  "))
        assertEquals(listOf("ahmed-al-ajamy"), searchReciters("احمد العجمي").map { it.id })
        assertEquals(listOf("muhammad-ayyoub"), searchReciters("ايوب").map { it.id })
        assertEquals(
            setOf(
                "husary",
                "husary-muallim",
                "husary-iza3a",
                "husary-mujawwad",
                "husary-warsh",
                "husary-qalun",
                "husary-duri",
            ),
            searchReciters("الحصري").map { it.id }.toSet(),
        )
        assertEquals(listOf("abdullah-kamel"), searchReciters("عبدالله كامل").map { it.id })
        assertEquals(listOf("abdulbari-thubaiti"), searchReciters("عبدالباري الثبيتي").map { it.id })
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
                    d to DownloadState(saved = mapOf(1 to 3)),
                    b to DownloadState(queue = listOf(1)),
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
        val all = Surahs.all.associate { it.number to it.ayahCount }
        assertEquals(VoiceSource.Offline, DownloadState(all).source())
        // Almost done still says it is downloading, never «١٠٠٪» before the last ayah.
        val almost = DownloadState(all + (114 to 5), queue = listOf(114), whole = true)
        assertEquals(VoiceSource.Downloading(99), almost.source())
        assertEquals(VoiceSource.Streaming, DownloadState(all - 2).source())
        assertEquals(VoiceSource.Streaming, DownloadState().source())
    }

    @Test
    fun aDownloadIsMeasuredAgainstWhatWasAskedFor() {
        // الإخلاص and الفلق have 4 and 5 ayahs, الناس has 6: one finished, one halfway, one waiting.
        val saved = mapOf(1 to 7, 112 to 4)
        val picked = DownloadState(saved, listOf(114, 113), progress = 0.5f, picked = setOf(112, 113, 114))
        assertEquals(7 * 100 / 15, picked.percent)
        // The whole counts البقرة as it arrives, and never less than what an earlier download left of it.
        val whole = DownloadState(mapOf(1 to 7), listOf(2, 3), progress = 0.5f, whole = true)
        assertEquals((7 + 143) * 100 / 6236, whole.percent)
        assertEquals((7 + 200) * 100 / 6236, whole.copy(saved = mapOf(1 to 7, 2 to 200)).percent)
        assertEquals(2, picked.surahs)
    }

    @Test
    fun eachSurahSaysHowFarItsOwnDownloadIs() {
        val state =
            DownloadState(
                saved = mapOf(1 to 7, 2 to 10),
                queue = listOf(3, 4, 5),
                progress = 0.5f,
                picked = setOf(4),
                whole = true,
                failedSurahs = setOf(6),
            )
        assertEquals(SurahDownload.Saved, state.surah(1))
        assertEquals(SurahDownload.Missing(), state.surah(2), "part of a surah is not a surah")
        assertEquals(SurahDownload.Running(0.5f), state.surah(3))
        assertEquals(SurahDownload.Waiting, state.surah(4))
        assertEquals(SurahDownload.Missing(), state.surah(5), "nobody asked for it by name")
        assertEquals(SurahDownload.Missing(failed = true), state.surah(6))
    }

    @Test
    fun theSurahListSaysWhereEachSurahWouldGoOn() {
        val paused = ListeningState(key = AyahKey(18, 10))
        val current = paused.copy(playing = true)
        val remembered = mapOf(18 to 10, 19 to 23, 20 to 1)
        assertEquals(SurahNote.Now(10), surahNote(18, current, remembered))
        assertEquals(SurahNote.StoppedAt(10), surahNote(18, paused, remembered))
        assertEquals(SurahNote.StoppedAt(23), surahNote(19, current, remembered))
        assertEquals(SurahNote.Details, surahNote(20, current, remembered))
        assertEquals(SurahNote.Details, surahNote(21, current, remembered))
        assertEquals(SurahNote.Details, surahNote(1, ListeningState(), emptyMap()))
        // An ayah heard in an excerpt is no place in its surah.
        val excerpt = current.copy(excerpt = ExcerptPlace(Excerpts.all.first { it.surah == 19 }), key = AyahKey(19, 16))
        assertEquals(SurahNote.StoppedAt(23), surahNote(19, excerpt, remembered))
    }
}
