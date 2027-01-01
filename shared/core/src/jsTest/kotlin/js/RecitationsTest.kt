package com.haithamassoli.aywabayan.core.js

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecitationsTest {
    @Test
    fun listsEveryVoiceWithTheSixFirst() {
        val all = recitations()
        assertEquals(295, all.size)
        assertContentEquals(
            arrayOf("husary", "minshawi", "alafasy", "abdulbasit", "sudais", "shuraym"),
            all.take(6).map { it.id }.toTypedArray(),
        )
        assertEquals(13, all.count { it.kind == "ayah" })
        assertTrue(all.all { it.bytes > 0 && it.name.isNotBlank() })
    }

    @Test
    fun givesTheFilesOfASurahReciter() {
        assertEquals(
            "https://mirrors.quranicaudio.com/tvquran/maher_al_mu3aiqly/002.mp3",
            surahAudioUrl("maher-muaiqly", 2),
        )
        assertEquals("https://web.wahy.net/api/verse-timing/17/2", surahTimingUrl("maher-muaiqly", 2))
        assertEquals("wahy", surahTimingKind("maher-muaiqly"))
        assertEquals(
            "https://download.quranicaudio.com/qdc/abdul_baset/mujawwad/9.mp3",
            surahAudioUrl("abdulbasit-mujawwad", 9),
        )
        assertEquals("qurancom", surahTimingKind("abdulbasit-mujawwad"))
        assertEquals("mp3quran", surahTimingKind("laayoun-al-kouchi-warsh"))
        assertEquals("itqan", surahTimingKind("omar-nabrawi"))
        assertEquals(
            "https://www.mp3quran.net/api/v3/ayat_timing?read=16&surah=1",
            formerTimingUrl("laayoun-al-kouchi-warsh", 1),
        )
        assertNull(formerTimingUrl("omar-nabrawi", 1))
        assertContentEquals(arrayOf(2, 3, 4, 5, 6, 7, 0), surahTimedAyahs("laayoun-al-kouchi-warsh", 1))
        assertNull(surahTimedAyahs("maher-muaiqly", 1))
    }

    @Test
    fun refusesWhatIsNotASurahFile() {
        assertNull(surahAudioUrl("husary", 1))
        assertNull(surahTimingKind("husary"))
        assertNull(surahAudioUrl("maher-muaiqly", 115))
        assertNull(surahTimingUrl("nobody", 1))
        assertNull(surahTimedAyahs("husary", 1))
    }

    @Test
    fun namesWhoIsHeardWhereAVoiceLacksTheSurah() {
        assertEquals("saleh-talib", voiceForSurah("saleh-talib", 25))
        assertEquals("husary", voiceForSurah("saleh-talib", 2))
        assertEquals("alafasy", voiceForSurah("alafasy-duri-kisai", 2))
        assertEquals("nobody", voiceForSurah("nobody", 2))
    }

    @Test
    fun flattensTheSpans() {
        assertContentEquals(arrayOf(0.0, 5.0, 5.0, 9.0), ayahSpans(arrayOf(2.0, 5.0), null, 9.0))
        assertContentEquals(arrayOf(1.0, 5.0, 5.0, -1.0), ayahSpans(arrayOf(2.0, 5.0), 1.0, null))
        assertEquals(0, ayahSpans(arrayOf(5.0, 2.0), null, null).size)
    }
}
