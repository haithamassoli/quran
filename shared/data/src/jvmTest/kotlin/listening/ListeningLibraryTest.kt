package com.haithamassoli.aywabayan.data.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.practice.AyahNumbering
import com.haithamassoli.aywabayan.core.practice.RecitationAudio
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.practice.SurahTiming
import com.haithamassoli.aywabayan.core.practice.mushafAyahs
import com.haithamassoli.aywabayan.core.practice.surahUrl
import com.haithamassoli.aywabayan.data.inFolder
import com.haithamassoli.aywabayan.data.network.SideBySide
import com.haithamassoli.aywabayan.data.network.UnansweredException
import com.haithamassoli.aywabayan.data.settings.createSettingsDataStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.testTimeSource
import okio.Path.Companion.toOkioPath
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ListeningLibraryTest {
    @Test
    fun recognizesMp3FramesAndTagsButRejectsErrorPages() {
        assertTrue(isMp3("ID3abcd".encodeToByteArray()))
        assertTrue(isMp3(byteArrayOf(-1, -5, 0, 1)))
        assertFalse(isMp3("<html>".encodeToByteArray()))
        assertFalse(isMp3(byteArrayOf()))
    }

    @Test
    fun interruptedDownloadResumesAcrossRestartsWithoutRefetchingAndPlaysOffline() =
        inFolder { root ->
            val settings = settingsIn(root)
            val fetched = mutableSetOf<String>()
            var online = true

            fun open() =
                DiskListeningLibrary(settings, { root.path }, fetch = { url, _ ->
                    check(online && fetched.add(url))
                    url.encodeToByteArray()
                })
            val library = open()
            val saved =
                ListeningPreferences(2, mapOf(1 to 4, 2 to 23), "husary", "INK", speed = 150, shuffle = "ALL")
            library.save(saved)
            library.clip("husary", AyahKey(1, 1))
            assertFailsWith<IOException> {
                library.download("husary", 2) { if (it.ayahs == 10) throw IOException("Disconnected") }
            }
            val restarted = open()
            assertEquals(saved, restarted.restore())
            assertEquals(mapOf(2 to 10), restarted.downloaded("husary"))
            val fractions = mutableListOf<Float>()
            restarted.download("husary", 2) { fractions += it.fraction }
            assertEquals(1f, fractions.last())
            restarted.download("husary", 1) {}
            restarted.download("husary", 114) {}
            // The ayah heard before the download came from the recent clips, not from the network again.
            assertEquals(7 + 286 + 6, fetched.size)
            assertEquals(mapOf(1 to 7, 2 to 286, 114 to 6), restarted.downloaded("husary"))
            online = false
            val path = restarted.clip("husary", AyahKey(114, 6)).source
            assertTrue(File(path).readText().endsWith("114006.mp3"))
            restarted.remove("husary", 2)
            assertEquals(mapOf(1 to 7, 114 to 6), restarted.downloaded("husary"))
            assertEquals(path, restarted.clip("husary", AyahKey(114, 6)).source)
            restarted.remove("husary")
            assertEquals(emptyMap(), restarted.downloaded("husary"))
        }

    @Test
    fun aSurahOfAyahsCountsUpFromWhatIsHereWhateverOrderTheyArriveIn() =
        inFolder { root ->
            val ayahs = ayahsOf(root) { delay(1_000L * (1 + it.hashCode().mod(3))) }
            assertFailsWith<IOException> {
                ayahs.download("husary", 2) { if (it.ayahs == 100) throw IOException("stopped") }
            }
            val steps = mutableListOf<SurahProgress>()
            ayahs.download("husary", 2) { steps += it }
            assertEquals((100..286).map { SurahProgress(it, it / 286f) }, steps)
            assertEquals(mapOf(2 to 286), ayahs.downloaded("husary"))
        }

    @Test
    fun ayahsGoOnAfterACutButARefusedOneEndsTheDownload() =
        inFolder { root ->
            var asked = 0
            val cut =
                ayahsOf(root) {
                    asked++
                    delay(1_000)
                    if (testScheduler.currentTime in 20_000..50_000) throw UnansweredException("cut")
                }
            cut.download("husary", 2) {}
            assertEquals(mapOf(2 to 286), cut.downloaded("husary"))
            assertTrue(asked < 286 + 12, "$asked requests")

            asked = 0
            val refused =
                ayahsOf(root) {
                    asked++
                    if (it.endsWith("003005.mp3")) throw IOException("404")
                    delay(1_000)
                }
            assertFailsWith<IOException> { refused.download("husary", 3) {} }
            assertTrue(asked <= 7, "$asked requests")
        }

    @Test
    fun anAyahToBeHeardGoesBeforeThoseOfADownload() =
        inFolder { root ->
            val asked = mutableListOf<String>()
            val ayahs =
                ayahsOf(root) {
                    asked += it.takeLast(10)
                    delay(if ("003200" in it) 60_000 else 1_000)
                }
            val download = launch { ayahs.download("husary", 2) {} }
            delay(10_500)
            ayahs.clip("husary", AyahKey(3, 200))
            val heard = asked.indexOf("003200.mp3")
            assertEquals(asked.size - 1, heard, "the download asked for more meanwhile")
            download.join()
            assertEquals(287, asked.size)
        }

    private fun TestScope.ayahsOf(
        root: File,
        meanwhile: suspend (String) -> Unit,
    ) = AyahRecitations(
        Mutex(),
        { root.toOkioPath() },
        fetch = { url, _ ->
            meanwhile(url)
            url.encodeToByteArray()
        },
        SideBySide(clock = testTimeSource),
    )

    @Test
    fun theReciterFoldersAreTheRecitersWithRecordingsOfTheirOwn() =
        inFolder { root ->
            val settings = settingsIn(root)
            val library = DiskListeningLibrary(settings, { root.path }, fetch = { url, _ -> url.encodeToByteArray() })
            // Nothing downloaded yet, not even the recitations folder.
            assertEquals(emptySet(), DiskListeningLibrary(settings, { "${root.path}/none" }).reciterFolders())
            // A root that cannot be listed is not an empty one: the store then counts every reciter.
            val notAFolder = File(root, "file").apply { writeText("") }
            assertFailsWith<IOException> { DiskListeningLibrary(settings, { notAFolder.path }).reciterFolders() }
            // A streamed clip goes to the recent clips, which are no reciter's folder.
            library.clip("alafasy", AyahKey(1, 1))
            assertFailsWith<IOException> {
                library.download("husary", 2) { if (it.ayahs == 3) throw IOException("Disconnected") }
            }
            val folders = library.reciterFolders()
            assertTrue("husary" in folders)
            assertFalse("alafasy" in folders)
            assertEquals(mapOf(2 to 3), library.downloaded("husary"))
            // The size is what removing frees: the reciter's own files, never the recent clips of another.
            val husary = File(root, "husary").listFiles().orEmpty().sumOf { it.length() }
            assertTrue(husary > 0)
            assertEquals(husary, library.bytes("husary"))
            // A surah still being written is not counted: a cancelled download deletes it as it stops.
            File(root, "husary/002.mp3.part").writeBytes(ByteArray(1_000))
            assertEquals(husary, library.bytes("husary"))
            assertEquals(0, library.bytes("alafasy"))
            library.remove("husary")
            assertFalse("husary" in library.reciterFolders())
            assertEquals(0, library.bytes("husary"))
        }

    @Test
    fun recentClipsHaveABoundAndDoNotMixReciters() =
        inFolder { root ->
            val settings = settingsIn(root)
            val library = DiskListeningLibrary(settings, { root.path }, fetch = { url, _ -> url.encodeToByteArray() })
            val first = library.clip("husary", AyahKey(2, 1)).source
            for (ayah in 2..100) library.clip("husary", AyahKey(2, ayah))
            val other = library.clip("alafasy", AyahKey(2, 1)).source
            assertFalse(File(first).exists())
            assertTrue(File(other).readText().contains("Alafasy"))
            assertEquals(100, File(root, "recent").list()?.size)
            assertEquals(emptyMap(), library.downloaded("husary"))
        }

    @Test
    fun anAyahHeardWhileItArrivesIsKeptOnlyOnceItIsWhole() =
        inFolder { root ->
            val whole = "ID3 the whole ayah".encodeToByteArray()
            var fetches = 0
            var isCut = true
            val library =
                DiskListeningLibrary(settingsIn(root), { root.path }, fetch = { _, onArriving ->
                    fetches++
                    val audio = ArrivingAudio(whole.size)
                    audio.put(0, whole, 5)
                    checkNotNull(onArriving)(audio)
                    if (isCut) throw IOException("Disconnected")
                    whole
                })
            val key = AyahKey(2, 282)
            val early = mutableListOf<RecitationClip>()

            suspend fun hear() =
                library.clip("husary", key) {
                    early += it
                    // The player has the sound, and nobody finds a file.
                    assertFalse(File(it.source).exists())
                }
            assertFailsWith<IOException> { hear() }
            assertTrue(library.stream("husary", key).source.startsWith("https://"))
            assertEquals(emptyList(), File(root, "recent").list().orEmpty().toList())
            assertEquals(emptyMap(), library.downloaded("husary"))

            isCut = false
            val kept = hear()
            assertEquals(early.map { it.source }.toSet(), setOf(kept.source))
            assertContentEquals(whole, File(kept.source).readBytes())
            // Heard again it is on the device: nothing arrives, and nothing is fetched.
            assertEquals(kept, hear())
            assertEquals(2, early.size)
            assertEquals(2, fetches)
        }

    @Test
    fun aFetchKnowsThatNobodyHearsItMeanwhile() =
        inFolder { root ->
            val heard = mutableListOf<Boolean>()
            val library =
                DiskListeningLibrary(settingsIn(root), { root.path }, fetch = { _, onArriving ->
                    heard += onArriving != null
                    "ID3".encodeToByteArray()
                })
            library.clip("husary", AyahKey(2, 282)) {}
            library.clip("husary", AyahKey(2, 283))
            assertEquals(listOf(true, false), heard)
        }

    @Test
    fun aSurahFileIsStreamedWithTheStretchOfTheAyahUntilItIsDownloaded() =
        inFolder { root ->
            val settings = settingsIn(root)
            val timings = mutableListOf<String>()
            val surahs = mutableListOf<String>()
            var online = true

            fun open() =
                DiskListeningLibrary(
                    settings,
                    { root.path },
                    fetch = { url, _ -> error("No file per ayah: $url") },
                    fetchTiming = { url ->
                        check(online)
                        timings += url
                        wahyTiming(Surahs.all[url.substringAfterLast('/').toInt() - 1].ayahCount)
                    },
                    fetchSurah = { url, target, progress ->
                        check(online)
                        surahs += url
                        progress(0.5f)
                        if (surahs.size == 2) throw IOException("Disconnected")
                        target.toFile().apply { parentFile.mkdirs() }.writeText(url)
                    },
                )
            val library = open()
            val reciter = Reciters.all.first { it.audio is RecitationAudio.PerSurah }
            val audio = reciter.audio as RecitationAudio.PerSurah

            val streamed = library.clip(reciter.id, AyahKey(2, 3))
            assertEquals(RecitationClip(surahUrl(audio, 2), 3_000, 4_000), streamed)
            library.clip(reciter.id, AyahKey(2, 4))
            assertEquals(1, timings.size, "One surah's timings serve all its ayahs")

            library.download(reciter.id, 2) {}
            assertFailsWith<IOException> { library.download(reciter.id, 114) {} }
            val restarted = open()
            assertEquals(mapOf(2 to 286), restarted.downloaded(reciter.id))
            val progress = mutableListOf<SurahProgress>()
            restarted.download(reciter.id, 114) { progress += it }
            // No ayah of a surah file plays offline before the whole file is there.
            assertEquals(listOf(SurahProgress(0, 0.5f), SurahProgress(6, 1f)), progress)
            restarted.download(reciter.id, 2) {}
            assertEquals(3, surahs.size, "A surah on the device was fetched again")
            assertEquals(2, timings.size, "Timings already on the device are not fetched again")

            online = false
            val offline = restarted.stream(reciter.id, AyahKey(114, 6))
            assertEquals(6_000L to null, offline.start to offline.end)
            assertTrue(File(offline.source).readText().endsWith("114.mp3"))
            restarted.remove(reciter.id, 114)
            assertEquals(mapOf(2 to 286), restarted.downloaded(reciter.id))
            restarted.remove(reciter.id)
            assertEquals(emptyMap(), restarted.downloaded(reciter.id))
            // The timings stay: streaming needs them too.
            online = true
            assertTrue(restarted.stream(reciter.id, AyahKey(114, 6)).source.startsWith("https://"))
            assertEquals(2, timings.size)
        }

    @Test
    fun whatThereIsOfASurahIsNoDownloadAndGoesWithADeletionOrAWeekLater() =
        inFolder { root ->
            val library =
                DiskListeningLibrary(
                    settingsIn(root),
                    { root.path },
                    fetchTiming = { wahyTiming(Surahs.all[it.substringAfterLast('/').toInt() - 1].ayahCount) },
                    fetchSurah = { _, target, _ -> target.toFile().apply { parentFile.mkdirs() }.writeText("whole") },
                )
            val reciter =
                Reciters.all.first { ((it.audio as? RecitationAudio.PerSurah)?.timing) is SurahTiming.Wahy }.id
            library.download(reciter, 1) {}
            val timing = File(root, "timing/$reciter/1.json")
            timing.copyTo(File(timing.parentFile, "2.json"))

            fun leave(daysAgo: Long) =
                listOf("2.mp3.part", "2.mp3.part.version").map { name ->
                    File(root, "$reciter/$name").apply {
                        writeBytes(ByteArray(1_000))
                        setLastModified(System.currentTimeMillis() - daysAgo * 24 * 3_600_000)
                    }
                }
            val recent = leave(daysAgo = 6)
            assertEquals(mapOf(1 to 7), library.downloaded(reciter))
            assertEquals(5, library.bytes(reciter))
            assertTrue(recent.all { it.exists() })
            library.remove(reciter, 2)
            assertFalse(recent.any { it.exists() })

            // The second one was left before the clock was set back.
            for (daysAgo in listOf(8L, -8L)) {
                val forgotten = leave(daysAgo)
                assertEquals(mapOf(1 to 7), library.downloaded(reciter))
                assertFalse(forgotten.any { it.exists() })
            }

            val last = leave(daysAgo = 0)
            library.remove(reciter)
            assertFalse(last.any { it.exists() })
        }

    @Test
    fun aSurahAskedForTwiceAtOnceIsFetchedOnce() =
        inFolder { root ->
            var fetches = 0
            val library =
                DiskListeningLibrary(
                    settingsIn(root),
                    { root.path },
                    fetchTiming = { wahyTiming(Surahs.all[it.substringAfterLast('/').toInt() - 1].ayahCount) },
                    fetchSurah = { _, target, _ ->
                        fetches++
                        delay(100)
                        target.toFile().apply { parentFile.mkdirs() }.writeText("whole")
                    },
                )
            val reciter =
                Reciters.all.first { ((it.audio as? RecitationAudio.PerSurah)?.timing) is SurahTiming.Wahy }.id
            List(2) { launch { library.download(reciter, 1) {} } }.joinAll()
            assertEquals(1, fetches)
        }

    @Test
    fun anAyahOfAPerAyahReciterIsStreamedUnlessItIsOnTheDevice() =
        inFolder { root ->
            val settings = settingsIn(root)
            val library = DiskListeningLibrary(settings, { root.path }, fetch = { url, _ -> url.encodeToByteArray() })
            assertEquals(
                "https://everyayah.com/data/Husary_128kbps/002001.mp3",
                library.stream("husary", AyahKey(2, 1)).source,
            )
            library.clip("husary", AyahKey(2, 1))
            assertTrue(File(library.stream("husary", AyahKey(2, 1)).source).exists())
        }

    @Test
    fun timingsBecomeOneStretchPerAyah() {
        val wahy = """{"ayas":[[1,10700],[2,16838],[3,22604]],"start":5000,"end":null}"""
        assertEquals(
            listOf(5_000L to 16_838L, 16_838L to 22_604L, 22_604L to null),
            parseTiming(SurahTiming.Wahy(85), wahy, 3).map { it.start to it.end },
        )
        val quranCom = """{"url":"x","ayas":[[1,0,4370,1,[[1,0,1040]]],[2,4370,9680,5,[]]]}"""
        assertEquals(
            listOf(0L to 4_370L, 4_370L to 9_680L),
            parseTiming(SurahTiming.QuranCom(2), quranCom, 2).map { it.start to it.end },
        )
    }

    @Test
    fun anAyahMissingFromTheTimingsIsHeardWithTheOneBefore() {
        val text = """{"ayas":[[1,0],[2,100],[4,300]],"start":null,"end":500}"""
        val spans = parseTiming(SurahTiming.Wahy(17), text, 5).map { it.start to it.end }
        assertEquals(listOf(0L to 100L, 100L to 300L, 100L to 300L, 300L to 500L, 300L to 500L), spans)
        // Quran.com's last timed ayah ends where its own words end, before the skipped one: run to the file's end.
        val quranCom = """{"url":"x","ayas":[[1,0,4370,1,[]],[2,4370,9680,5,[]]]}"""
        assertEquals(
            listOf(0L to 4_370L, 4_370L to null, 4_370L to null),
            parseTiming(SurahTiming.QuranCom(2), quranCom, 3).map { it.start to it.end },
        )
    }

    @Test
    fun mp3QuranTimesTheOpeningAsAyahZero() {
        val text =
            """[{"ayah":0,"start_time":0,"end_time":3503},{"ayah":1,"start_time":3920,"end_time":6061,"x":null},""" +
                """{"ayah":2,"start_time":6460,"end_time":8140}]"""
        val spans = parseTiming(SurahTiming.Mp3Quran("muhammad-luhaidan/r1"), text, 2).map { it.start to it.end }
        assertEquals(listOf(0L to 6_460L, 6_460L to 8_140L), spans)
        val broken = text.replace(""","end_time":8140""", "")
        assertFailsWith<IOException> { parseTiming(SurahTiming.Mp3Quran("muhammad-luhaidan/r1"), broken, 2) }
    }

    @Test
    fun whatTheReciterRepeatsIsHeardWithTheAyahsAroundIt() {
        val timing = SurahTiming.Mp3Quran("tareq-daawob/r1")
        // The isti'adha, the basmala, and the second ayah once more after the third.
        val rows = "[-1,0,900],[0,900,2000],[1,2100,3000],[2,3000,4000],[3,4000,5000],[2,5000,6000],[3,6000,7000]"

        fun spans(
            rows: String,
            ayahs: Int,
        ) = parseTiming(timing, """{"data":{"surah":1,"ayahs":[$rows]},"meta":{}}""", ayahs).map { it.start to it.end }
        assertEquals(listOf(0L to 3_000L, 3_000L to 4_000L, 4_000L to 7_000L), spans(rows, 3))
        assertEquals(4_000L to 8_000L, spans("$rows,[4,8000,9000]", 4)[2])
        // An ayah heard for the first time after a later one is not a repetition.
        assertFailsWith<IOException> { spans("[1,0,1000],[3,1000,2000],[2,2000,3000]", 3) }
        // Without the basmala aloud the first ayah timed is the second: both are heard from the beginning.
        assertEquals(listOf(0L to 2_000L, 0L to 2_000L, 2_000L to 3_000L), spans("[2,900,2000],[3,2000,3000]", 3))
    }

    @Test
    fun itqanTimesEachAyahByItsKey() {
        val timing = SurahTiming.Itqan(37, "1.1", "with-fx")
        val rows =
            """{"ayah_key":"112:1","start_ms":11910,"end_ms":14670,"duration_ms":2760},""" +
                """{"ayah_key":"112:2","start_ms":14670,"end_ms":17363}"""
        val text = """{"results":[{"surah_number":112,"ayahs_timings":[$rows]}],"count":1}"""
        val spans = parseTiming(timing, text, 2).map { it.start to it.end }
        assertEquals(listOf(0L to 14_670L, 14_670L to 17_363L), spans)
        assertFailsWith<IOException> { parseTiming(timing, text.replace("\"112:2\"", "null"), 2) }
        assertFailsWith<IOException> { parseTiming(timing, """{"results":[]}""", 2) }
    }

    @Test
    fun aRecitationOfWarshIsCutAtTheAyahsOfTheMushaf() {
        fun spans(
            starts: List<Int>,
            surah: Int,
        ): List<Pair<Long, Long?>> {
            val text = starts.withIndex().joinToString(",", """{"ayas":[""", "]}") { (i, at) -> "[${i + 1},$at]" }
            val timing = SurahTiming.Wahy(79)
            val ayahs = Surahs.all[surah - 1].ayahCount
            return parseTiming(timing, text, ayahs, AyahNumbering.WARSH.mushafAyahs(surah)).map { it.start to it.end }
        }
        // The basmala is what comes before the first ayah, and the last ayah of Hafs holds two of Warsh.
        val fatihah = spans(listOf(1_000, 2_000, 3_000, 4_000, 5_000, 6_000, 7_000), 1)
        assertEquals(listOf(0L to 1_000L, 1_000L to 2_000L), fatihah.take(2))
        assertEquals(6_000L to null, fatihah.last())
        // MP3Quran also times the end, which the last ayah takes from the one of Warsh inside it.
        val timed = (1..7).joinToString(",", "[", "]") { """{"ayah":$it,"start_time":${it}000,"end_time":${it}900}""" }
        val kouchi = SurahTiming.Mp3Quran("laayoun-kouchi/r1")
        val end = parseTiming(kouchi, timed, 7, AyahNumbering.WARSH.mushafAyahs(1)).last()
        assertEquals(6_000L to 7_900L, end.start to end.end)
        // Without a time of its own it is heard with the first.
        assertEquals(List(2) { 0L to 2_000L }, spans(listOf(0) + (2..7).map { it * 1_000 }, 1).take(2))
        // «الذي أطعمهم من جوع وآمنهم من خوف»: Warsh divides it, and joins the last two ayahs of al-Ma'un.
        assertEquals(listOf(4_000L to null), spans((1..5).map { it * 1_000 }, 106).takeLast(1))
        assertEquals(List(2) { 6_000L to null }, spans((1..6).map { it * 1_000 }, 107).takeLast(2))
    }

    @Test
    fun timingsOfAnotherSurahOrOutOfOrderAreRefused() {
        val refused =
            listOf(
                """<html>""",
                """{"ayas":[[2,0],[3,100]]}""",
                """{"ayas":[[1,0],[1,100]]}""",
                """{"ayas":[[1,0],[2,100],[3,50]]}""",
                """{"ayas":[[1,0],[2,100],[9,200]]}""",
                """{"ayas":[[1,0]]}""",
                """{"ayas":[[1,"a"]]}""",
            )
        for (text in refused) {
            assertFailsWith<okio.IOException>(text) { parseTiming(SurahTiming.Wahy(17), text, 8) }
        }
    }

    private fun settingsIn(root: File) = createSettingsDataStore { File(root, "listening.preferences_pb").path }
}

/** Wahy's own alignment of a surah where each ayah lasts a second. */
private fun wahyTiming(ayahs: Int) =
    (1..ayahs).joinToString(",", """{"ayas":[""", """],"start":null,"end":null}""") { "[$it,${it * 1000}]" }
