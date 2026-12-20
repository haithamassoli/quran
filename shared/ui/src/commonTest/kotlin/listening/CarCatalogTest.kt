package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.TOTAL_AYAHS
import com.haithamassoli.aywabayan.core.practice.Reciters
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CarCatalogTest {
    private val labels =
        CarLabels(
            surahs = "السور",
            reciters = "القرّاء",
            downloads = "المنزّلة",
            resume = "متابعة",
            offline = "دون اتصال",
            resumeDetail = { surah, ayah, reciter -> "$surah $ayah $reciter" },
            now = { "الآن $it" },
            stoppedAt = { "عند $it" },
            ayahs = { "$it آية" },
        )

    @Test
    fun everyRowACarSendsBackNamesWhatItShowed() {
        val state = ListeningState(ready = true)
        val rows = CarFolder.all.flatMap { carItems(it, state.withDownloads(), emptyMap(), labels).orEmpty() }
        assertEquals(1 + Surahs.all.size + Reciters.all.size + 1, rows.size)
        for (row in rows) {
            val choice = CarChoice.of(row.id)
            assertEquals(row.id, choice?.id, row.id)
            assertEquals(row.toString(), carItem(choice!!, state.withDownloads(), emptyMap(), labels).toString())
        }
    }

    @Test
    fun anIdentifierTheListsNeverWroteNamesNothing() {
        for (id in listOf(
            "",
            "root",
            "surah/0",
            "surah/115",
            "surah/x",
            "surah/",
            "reciter/",
            "reciter/nobody",
            "/sdcard/a.mp3",
        )) {
            assertNull(CarChoice.of(id), id)
        }
        assertNull(carItems("surah/2", ListeningState(ready = true), emptyMap(), labels))
    }

    @Test
    fun theListsLeadWithWhatIsBeingHeard() {
        val voice = Reciters.require("alafasy")
        val state = ListeningState(ready = true, key = AyahKey(18, 10), reciter = voice, playing = true)
        val root = carItems(CarFolder.ROOT, state, emptyMap(), labels)!!
        assertEquals(CarFolder.all, root.map { it.id })
        assertTrue(root.none { it.playable })

        val surahs = carItems(CarFolder.SURAHS, state, mapOf(2 to 255), labels)!!
        assertEquals(CarChoice.Resume.id, surahs.first().id)
        assertEquals("الكهف ١٠ ${voice.name}", surahs.first().subtitle)
        assertEquals(listOf("surah/18"), surahs.filter { it.current }.map { it.id })
        assertEquals("الآن ١٠", surahs.single { it.id == "surah/18" }.subtitle)
        assertEquals("عند ٢٥٥", surahs.single { it.id == "surah/2" }.subtitle)
        assertEquals("7 آية", surahs.single { it.id == "surah/1" }.subtitle)

        val voices = carItems(CarFolder.RECITERS, state, emptyMap(), labels)!!
        assertEquals(
            listOf(voice.id),
            voices.filter { it.current }.map {
                CarChoice.of(it.id).let { c ->
                    (c as CarChoice.Voice).reciter.id
                }
            },
        )
        assertEquals("reciter/${voice.id}", voices.first().id)

        // Paused, nothing is marked as heard.
        val paused = state.copy(playing = false)
        assertTrue(carItems(CarFolder.SURAHS, paused, emptyMap(), labels)!!.none { it.current })
        assertEquals(
            "عند ١٠",
            carItems(CarFolder.SURAHS, paused, emptyMap(), labels)!!.single { it.id == "surah/18" }.subtitle,
        )
    }

    @Test
    fun onlyAVoiceDownloadedInFullIsListedForTheRoad() {
        val state = ListeningState(ready = true).withDownloads()
        val rows = carItems(CarFolder.DOWNLOADS, state, emptyMap(), labels)!!
        assertEquals(listOf("reciter/minshawi"), rows.map { it.id })
        assertEquals("دون اتصال", rows.single().subtitle)
        assertEquals(
            "",
            carItems(CarFolder.RECITERS, state, emptyMap(), labels)!!
                .single {
                    it.id == "reciter/husary"
                }.subtitle,
        )
    }

    @Test
    fun aSpokenRequestPlaysTheSurahOrVoiceItNames() {
        assertEquals(CarChoice.Resume, carSearch("  "))
        assertEquals(CarChoice.Surah(18), carSearch("الكهف"))
        assertEquals(CarChoice.Surah(18), carSearch("سورة الكهف"))
        assertEquals(CarChoice.Surah(18), carSearch("Surah Al Kahf"))
        assertEquals(CarChoice.Surah(36), carSearch("يس"))
        assertEquals(CarChoice.Voice(Reciters.require("alafasy")), carSearch("العفاسي"))
        assertNull(carSearch("سورة"))
        assertNull(carSearch("لا شيء بهذا الاسم"))
        assertEquals(emptyList(), carMatches("سورة"))
        assertTrue(carMatches("الحصري").all { it is CarChoice.Voice })
    }

    /** Husary halfway through his download, Minshawi complete. */
    private fun ListeningState.withDownloads() =
        copy(
            downloads =
                mapOf(
                    Reciters.require("husary") to DownloadState(TOTAL_AYAHS / 2, active = true),
                    Reciters.require("minshawi") to DownloadState(TOTAL_AYAHS),
                ),
        )
}
