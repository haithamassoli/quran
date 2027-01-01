package com.haithamassoli.aywabayan.core.backup

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class BackupJsonTest {
    @Test
    fun aBackupReadsBackAsItWasWritten() {
        val backup = sampleBackup()

        val read = decodeBackup(encodeBackup(backup))

        assertEquals(backup, assertIs<BackupReading.Valid>(read).backup)
    }

    @Test
    fun aFileMissingASectionChangesNothing() {
        // A cut file must not pass for one whose reader has no notes: replacing would erase them.
        val text = withoutKey(encodeBackup(sampleBackup()), "saved")

        assertEquals(BackupProblem.DAMAGED, problemOf(text))
    }

    @Test
    fun aFileMadeBeforeAnOptionLeavesItUnknown() {
        val root = Json.parseToJsonElement(encodeBackup(sampleBackup())).jsonObject
        val later = setOf("hideGuides", "hideNumbers", "teacher", "checks", "pages", "vibration", "hifz")
        val before = JsonObject(root.getValue("memorization").jsonObject - later)

        val laterDisplay =
            setOf(
                "ornaments",
                "whiteBackground",
                "creamBackground",
                "tajweedFocus",
                "similarMarks",
                "similarEverywhere",
            )
        val display = JsonObject(root.getValue("display").jsonObject - laterDisplay)

        val listening =
            JsonObject(
                root.getValue("listening").jsonObject - setOf("favoriteReciters", "favoriteExcerpts", "favoriteRadio"),
            )

        val read =
            decodeBackup(
                JsonObject(root + mapOf("memorization" to before, "display" to display, "listening" to listening))
                    .toString(),
            )

        val memorization =
            sampleMemorization()
                .copy(
                    hideGuides = null,
                    hideNumbers = null,
                    teacher = null,
                    checks = null,
                    pages = null,
                    vibration = null,
                )
        val sample = sampleBackup()
        assertEquals(
            sample.copy(
                memorization = memorization,
                listening =
                    sample.listening.copy(favoriteReciters = null, favoriteExcerpts = null, favoriteRadio = null),
                display =
                    sample.display.copy(
                        ornaments = null,
                        whiteBackground = null,
                        creamBackground = null,
                        tajweedFocus = null,
                        similarMarks = null,
                        similarEverywhere = null,
                    ),
            ),
            assertIs<BackupReading.Valid>(read).backup,
        )
    }

    @Test
    fun aReportNeedsNoListOfPlacesButIsWrittenWithOne() {
        // Earlier versions refuse a file whose reports are without the key.
        val sample = sampleBackup()
        val report =
            sample.memorization.reports
                .single()
                .copy(ambiguous = emptyList())
        val backup = sample.copy(memorization = sample.memorization.copy(reports = listOf(report)))
        val text = encodeBackup(backup)
        val key = Regex(""",\s*"ambiguous":\s*\[\]""")
        assertTrue(key in text)

        assertEquals(backup, assertIs<BackupReading.Valid>(decodeBackup(text.replace(key, ""))).backup)
    }

    @Test
    fun aColourOfTheFramesOnlyANewerAppHasLeavesTheRestReadable() {
        val text = encodeBackup(sampleBackup()).replace(""""ornaments":"green"""", """"ornaments":"newer"""")
        assertTrue(""""ornaments":"newer"""" in text)

        val sample = sampleBackup()
        assertEquals(
            sample.copy(display = sample.display.copy(ornaments = null)),
            assertIs<BackupReading.Valid>(decodeBackup(text)).backup,
        )
        // A theme every version has always known is still checked.
        assertEquals(
            BackupProblem.DAMAGED,
            problemOf(encodeBackup(sample).replace(""""theme":"dark"""", """"theme":"newer"""")),
        )
    }

    @Test
    fun aTajweedRuleOnlyANewerAppHasLeavesTheRestReadable() {
        val text = encodeBackup(sampleBackup()).replace(""""tajweedFocus":"qalqalah"""", """"tajweedFocus":"idgham"""")
        assertTrue("idgham" in text)

        val sample = sampleBackup()
        assertEquals(
            sample.copy(display = sample.display.copy(tajweedFocus = null)),
            assertIs<BackupReading.Valid>(decodeBackup(text)).backup,
        )
    }

    @Test
    fun aNewerVersionIsToldApartFromADamagedFile() {
        val text = withKey(encodeBackup(sampleBackup()), "version", JsonPrimitive(BACKUP_VERSION + 1))

        assertEquals(BackupProblem.NEWER_VERSION, problemOf(text))
    }

    @Test
    fun aNoteWithBytesThatAreNotUtf8IsDamagedNotChanged() {
        val bytes = encodeBackup(sampleBackup()).encodeToByteArray()
        val note = bytes.indexOfFirst { it == 0xD8.toByte() }
        bytes[note] = 0xFF.toByte()

        val reading = decodeBackup(bytes)

        assertEquals(BackupProblem.DAMAGED, (reading as BackupReading.Invalid).problem)
        val binary = decodeBackup(byteArrayOf(0x25, 0xFF.toByte()))
        assertEquals(BackupProblem.NOT_JSON, (binary as BackupReading.Invalid).problem)
    }

    @Test
    fun anotherFileIsNotABackup() {
        assertEquals(BackupProblem.NOT_JSON, problemOf("{\"a\":"))
        assertEquals(BackupProblem.DAMAGED, problemOf(encodeBackup(sampleBackup()).dropLast(20)))
        assertEquals(BackupProblem.NOT_A_BACKUP, problemOf("""{"bookmarks":[]}"""))
        assertEquals(BackupProblem.NOT_A_BACKUP, problemOf("[]"))
    }

    @Test
    fun referencesMustBeCanonical() {
        // Leading zeros or Arabic-Indic digits would make two keys for one ayah, and a duplicate row on import.
        val padded = sampleBackup().copy(saved = listOf(saved("2:0255", note = null)))
        val missing = sampleBackup().copy(saved = listOf(saved("1:8", note = null)))
        val position = sampleBackup().let { it.copy(listening = it.listening.copy(positions = mapOf("018" to 10))) }

        assertEquals(BackupProblem.DAMAGED, problemOf(encodeBackup(padded)))
        assertEquals(BackupProblem.DAMAGED, problemOf(encodeBackup(missing)))
        assertEquals(BackupProblem.DAMAGED, problemOf(encodeBackup(position)))
    }

    @Test
    fun aStarAndANoteOnOneAyahAreTwoEntriesButNotTwice() {
        val both = sampleBackup().copy(saved = listOf(saved("2:255", null), saved("2:255", "آية الكرسي")))
        val twice = sampleBackup().copy(saved = listOf(saved("2:255", null), saved("2:255", null)))

        assertIs<BackupReading.Valid>(decodeBackup(encodeBackup(both)))
        assertEquals(BackupProblem.DAMAGED, problemOf(encodeBackup(twice)))
    }

    @Test
    fun anUnknownBookIsKeptForAVersionThatKnowsIt() {
        val backup = sampleBackup().copy(saved = listOf(saved("2:255", null).copy(source = "a-later-book")))

        assertIs<BackupReading.Valid>(decodeBackup(encodeBackup(backup)))
    }

    @Test
    fun aNoteCarriesOnlyTheSoundsTheAppsShow() {
        val memorization = sampleMemorization()
        val warning = ReportWarningBackup("2:2:1", "consonant_qaf_kaf", "<b>", "ك")
        val report = memorization.reports.single().copy(warnings = listOf(warning))
        val backup = sampleBackup().copy(memorization = memorization.copy(reports = listOf(report)))

        assertEquals(BackupProblem.DAMAGED, problemOf(encodeBackup(backup)))
    }

    @Test
    fun historyAndReportsBeyondWhatTheAppsKeepAreDropped() {
        val sessions = List(MAX_HISTORY + 5) { ReadingSessionBackup(1, it + 1, TIME + it) }
        val backup = sampleBackup().copy(reading = sampleBackup().reading.copy(history = sessions))

        val read = assertIs<BackupReading.Valid>(decodeBackup(encodeBackup(backup))).backup

        assertEquals(sessions.take(MAX_HISTORY), read.reading.history)
    }

    @Test
    fun comparisonsNameTwoAyahsInMushafOrder() {
        val memorization = sampleBackup().memorization
        val reversed = sampleBackup().copy(memorization = memorization.copy(comparisons = mapOf("2:4|2:3" to "")))

        assertEquals(BackupProblem.DAMAGED, problemOf(encodeBackup(reversed)))
    }

    @Test
    fun webBookNumbersPreferTheBundledBook() {
        assertEquals("moyassar", WebBooks.sourceOf(2))
        assertEquals(2, WebBooks.numberOf("moyassar"))
        // Wahy's id for the same book, as a web download would carry it, maps to the same slug.
        assertEquals("moyassar", WebBooks.sourceOf(54))
        assertEquals(IRAB_SOURCE, WebBooks.sourceOf(0))
        assertEquals(-1, WebBooks.numberOf(NOZOOL_SOURCE))
        assertEquals(null, WebBooks.numberOf("a-later-book"))
    }

    private fun problemOf(text: String) = assertIs<BackupReading.Invalid>(decodeBackup(text)).problem

    private fun withoutKey(
        text: String,
        key: String,
    ) = JsonObject(Json.parseToJsonElement(text).jsonObject - key).toString()

    private fun withKey(
        text: String,
        key: String,
        value: JsonPrimitive,
    ) = JsonObject(Json.parseToJsonElement(text).jsonObject + (key to value)).toString()
}

private const val TIME = 1_797_854_400_000L

private fun saved(
    ayah: String,
    note: String?,
) = SavedBackup(ayah, source = null, page = 42, updatedAt = TIME, note = note)

internal fun sampleBackup() =
    Backup(
        exportedAt = TIME,
        source = BackupPlatform.ANDROID,
        bookmarks =
            listOf(
                BookmarkBackup("ورد الفجر", BookmarkColorBackup.RED, BookmarkPlacementBackup("2:255", null, 42, TIME)),
                BookmarkBackup(null, BookmarkColorBackup.YELLOW, null),
            ),
        saved = listOf(saved("2:255", null), saved("2:255", "آية الكرسي"), saved("1:1", null).copy(source = "saadi")),
        annotations = listOf(sampleAnnotation()),
        reading =
            ReadingBackup(
                lastPage = 42,
                mode = PageModeBackup.TAFSIR,
                history = listOf(ReadingSessionBackup(40, 42, TIME)),
            ),
        memorization = sampleMemorization(),
        listening =
            ListeningBackup(
                surah = 18,
                positions = mapOf("18" to 10),
                reciter = "husary",
                speed = 125,
                background = ListeningBackgroundBackup.SKY,
                shuffle = ListeningShuffleBackup.RECITER,
                favoriteReciters = listOf("husary", "of-a-newer-version"),
                favoriteExcerpts = listOf("tvquran-707"),
                favoriteRadio = listOf("saudi", "translation_quran_Korean"),
            ),
        display =
            DisplayBackup(
                theme = ThemeBackup.DARK,
                blackBackground = true,
                whiteBackground = true,
                creamBackground = false,
                ornaments = OrnamentsBackup.GREEN,
                tajweedFocus = TajweedFocusBackup.QALQALAH,
                topicSections = false,
                similarMarks = true,
                similarEverywhere = true,
                textMushafScale = 1.25f,
                tafsirTextScale = 1f,
                verticalScroll = false,
                compactSpread = null,
                keepAwake = true,
                tafsirSelection = listOf("moyassar", IRAB_SOURCE),
            ),
        sharing =
            SharingBackup(
                ShareFormatBackup.TEXT,
                ShareScriptBackup.PARTIAL,
                "saadi",
                ShareImageThemeBackup.DARK,
                showAppName = false,
                link = false,
            ),
        downloads = DownloadsBackup(tafsirs = listOf("saadi"), reciters = listOf("husary")),
    )

private fun sampleAnnotation() =
    AnnotationBackup(
        id = "a1",
        ayah = "1:2",
        source = "moyassar",
        page = 1,
        segment = 0,
        count = 2,
        quote = "الحمد لله",
        quoteKey = "k",
        beforeKey = "",
        afterKey = "after",
        color = "benefit",
        note = null,
        createdAt = TIME,
        updatedAt = TIME,
    )

private fun sampleMemorization() =
    MemorizationBackup(
        tenths = 9,
        defaultColor = MarkColorBackup.BLUE,
        byWord = true,
        pronunciation = null,
        marks = mapOf("2:255:3" to WordMarkBackup(42, MarkColorBackup.GREEN)),
        comparisons = mapOf("2:3|2:4" to ""),
        dailyPlan = DailyPlanBackup(1, 20_000, 2, 5, 10, 20_001, listOf(1, 2)),
        review =
            ReviewBackup(
                peeks = mapOf("2:255:3" to 2),
                retries = mapOf("2:255" to 1),
                confirmed = listOf("2:255", "2:256:4"),
                mastered = listOf("1:1"),
            ),
        reports =
            listOf(
                ReportBackup(
                    timestamp = TIME,
                    first = "2:1",
                    range = null,
                    seconds = 60,
                    ayahs = 5,
                    hints = 1,
                    warnings =
                        listOf(
                            ReportWarningBackup("2:2:1", "consonant_qaf_kaf", "ق", "ك"),
                            ReportWarningBackup("2:2:2", "madd_natural", madd = "a_later_rule", held = 3),
                        ),
                    ambiguous = listOf("2:3"),
                ),
            ),
        hideGuides = true,
        hideNumbers = false,
        teacher = true,
        checks = listOf("letters", "madd"),
        pages = listOf(PageResultBackup(42, TIME, 128, 1, 0)),
        vibration = false,
    )
