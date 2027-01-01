package com.haithamassoli.aywabayan.core.radio

import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.backup.BackupIds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RadioProgramsTest {
    @Test
    fun everyProgramHasItsOwnIdAndAnAddressAPlayerTakes() {
        val all = RadioPrograms.all
        assertEquals(all.size, all.distinctBy { it.id }.size)
        assertEquals(all.size, all.distinctBy { it.url }.size)
        for (program in all) {
            assertTrue(BackupIds.isReciter(program.id), program.id)
            // The system blocks anything else, and the privacy page promises it.
            assertTrue(Regex("https://[!-~]+").matches(program.url), program.url)
            assertTrue(program.name.isNotBlank() && program.detail.isNotBlank(), program.id)
        }
    }

    @Test
    fun everySectionIsAListFromItsFirstProgramToItsLast() {
        for (section in RadioSection.entries) {
            val programs = RadioPrograms.of(section)
            assertNull(RadioPrograms.before(programs.first()))
            assertNull(RadioPrograms.after(programs.last()))
            assertEquals(programs, generateSequence(programs.first(), RadioPrograms::after).toList())
        }
    }

    @Test
    fun theReadTafsirExplainsEverySurahToItsEnd() {
        for (surah in Surahs.all) {
            val ends = tabariParts[surah.number] ?: continue
            assertEquals(ends.sorted().distinct(), ends, surah.nameEnglish)
            assertEquals(surah.ayahCount, ends.last(), surah.nameEnglish)
        }
        val second = assertNotNull(RadioPrograms.find("tabari-2-26"))
        assertEquals("الآيات ٢٦–٤٣", second.detail)
        assertEquals("https://server17.mp3quran.net/tafseer/tabri/002-26-43.mp3", second.url)
    }

    @Test
    fun theTitleOfAStationIsToldInArabic() {
        fun title(
            station: String,
            title: String,
        ) = assertNotNull(RadioPrograms.find(station), station).nowPlaying(title)

        assertEquals("سورة المائدة", title("ali_jaber", "Ali Jaber - Al-Ma'idah"))
        assertEquals("سورة هود", title("yousef_alshoaey", "Yousef Al-Shoowayie'e - 011-Hood"))
        assertEquals("سورة طه", title("slaah_bukhatir", "Salah Bukatir - Ta\u00ADHa"))
        assertEquals("سورة القلم", title("ahmad_deban", "Ahmad Deban  القارئ أحمد ديبان - 068 Al-Qalam القلم"))
        assertEquals("سورة إبراهيم", title("neamah_alhassan", "N'amah Alhassan - سورة ابراهيم"))
        assertEquals("سورة غافر", title("abdulrahman_almajed", "القارئ عبدالرحمن الماجد - Abdulrahman Al-Majed - غافر"))
        assertEquals("سورة يونس", title("mohammed_osman_khan", "010"))
        // In a mix the number counts the files.
        assertEquals(
            "سعد الغامدي، إن الله لا يظلم الناس شيئا",
            title("tarateel", "065-سعد الغامدي - إن الله لا يظلم الناس شيئا"),
        )
        assertEquals("موسى عليه السلام", title("alanbiya", "موسى عليه السلام - 5"))
        // Nothing an Arabic reader can use: the station's own name, Latin letters, another encoding.
        for (useless in listOf("أذكار الصباح", "Almukhtasar fi tafsir", "ÇáÊÑÌãÉ - eid", "")) {
            assertNull(title("athkar_sabah", useless), useless)
        }
    }
}
