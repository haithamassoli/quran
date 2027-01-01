package com.haithamassoli.aywabayan.data.backup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.room3.Room
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.backup.BackupPlatform
import com.haithamassoli.aywabayan.core.backup.BackupReading
import com.haithamassoli.aywabayan.core.backup.DownloadsBackup
import com.haithamassoli.aywabayan.core.backup.ThemeBackup
import com.haithamassoli.aywabayan.core.backup.decodeBackup
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzKnown
import com.haithamassoli.aywabayan.core.hifz.HifzPath
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.hifz.after
import com.haithamassoli.aywabayan.core.practice.CheckGroup
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdTaps
import com.haithamassoli.aywabayan.core.wird.after
import com.haithamassoli.aywabayan.data.annotations.AnnotationPassage
import com.haithamassoli.aywabayan.data.annotations.RoomTafsirAnnotationRepository
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.data.bookmarks.RoomBookmarkRepository
import com.haithamassoli.aywabayan.data.db.AyWaBayanDatabase
import com.haithamassoli.aywabayan.data.db.buildAyWaBayanDatabase
import com.haithamassoli.aywabayan.data.hifz.DataStoreHifzRepository
import com.haithamassoli.aywabayan.data.history.RoomReadingHistoryRepository
import com.haithamassoli.aywabayan.data.listening.LISTENING_PREFERENCES
import com.haithamassoli.aywabayan.data.listening.ListeningPreferences
import com.haithamassoli.aywabayan.data.mushaf.OnePageMushaf
import com.haithamassoli.aywabayan.data.radio.RadioPreferences
import com.haithamassoli.aywabayan.data.radio.radioOf
import com.haithamassoli.aywabayan.data.radio.setRadio
import com.haithamassoli.aywabayan.data.saved.RoomSavedAyahRepository
import com.haithamassoli.aywabayan.data.settings.DataStoreSettingsRepository
import com.haithamassoli.aywabayan.data.settings.InMemoryPreferencesDataStore
import com.haithamassoli.aywabayan.data.settings.MEMORIZATION
import com.haithamassoli.aywabayan.data.settings.MEMORIZATION_UNREADABLE
import com.haithamassoli.aywabayan.data.settings.MarkColor
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.data.settings.PageMode
import com.haithamassoli.aywabayan.data.settings.PageResult
import com.haithamassoli.aywabayan.data.settings.PracticeReport
import com.haithamassoli.aywabayan.data.settings.ReportWarning
import com.haithamassoli.aywabayan.data.settings.SYNC_RECORD
import com.haithamassoli.aywabayan.data.settings.TajweedFocus
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import com.haithamassoli.aywabayan.data.settings.WordMark
import com.haithamassoli.aywabayan.data.wird.DataStoreWirdRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UserDataBackupTest {
    private val phone = Device()
    private val tablet = Device()

    @AfterTest
    fun close() {
        phone.close()
        tablet.close()
    }

    @Test
    fun anImportGivesTheOtherDeviceTheSameData() =
        runTest {
            phone.fill()

            tablet.backup.restore(phone.exported())

            // What the tablet exports now is what the phone exported, but for when and what it had downloaded.
            assertEquals(
                phone.exported().copy(exportedAt = 0, downloads = NONE),
                tablet.exported().copy(exportedAt = 0, downloads = NONE),
            )
            assertEquals(
                listOf("ورد الفجر", null, null, null),
                tablet.bookmarks.bookmarks
                    .first()
                    .map { it.name },
            )
            assertEquals(
                "آية الكرسي",
                tablet.saved
                    .entries(notes = true)
                    .first()
                    .single()
                    .note,
            )
            assertEquals(42, tablet.settings.lastPage.first())
            assertEquals(PageMode.TAFSIR, tablet.settings.pageMode.first())
        }

    @Test
    fun aFileMadeBeforeTheStarsOfADeviceThatNeverListenedChoosesNoSurah() =
        runTest {
            val file = phone.exported()
            val listening = file.listening.copy(shuffle = null, favoriteReciters = null, favoriteExcerpts = null)

            tablet.backup.restore(file.copy(listening = listening))

            assertNull(tablet.store.data.first()[LISTENING_PREFERENCES])
        }

    @Test
    fun aFileMadeBeforeTheStarsLeavesThoseOfTheDevice() =
        runTest {
            val file = phone.exported()
            val older =
                file.listening.copy(
                    surah = 18,
                    favoriteReciters = null,
                    favoriteExcerpts = null,
                    favoriteRadio = null,
                )
            val stars =
                ListeningPreferences(favoriteReciters = setOf("husary"), favoriteExcerpts = setOf("abkar-20-37"))
            tablet.store.edit {
                it[LISTENING_PREFERENCES] = Json.encodeToString(stars)
                it.setRadio(RadioPreferences(last = "saudi", favorites = setOf("channel-quran")))
            }

            tablet.backup.restore(file.copy(listening = older))
            val kept = tablet.exported().listening
            assertEquals(18, kept.surah)
            assertEquals(listOf("husary"), kept.favoriteReciters)
            assertEquals(listOf("abkar-20-37"), kept.favoriteExcerpts)
            assertEquals(listOf("channel-quran"), kept.favoriteRadio)

            // One that has the lists, though empty, replaces them.
            tablet.backup.restore(file)
            assertEquals(emptyList(), tablet.exported().listening.favoriteReciters)
            assertEquals(RadioPreferences(last = "saudi"), radioOf(tablet.store.data.first()))
        }

    @Test
    fun anImportReplacesTheBookmarksANewInstallStartsWith() =
        runTest {
            phone.fill()
            phone.bookmarks.bookmarks
                .first()
                .drop(1)
                .forEach { phone.bookmarks.delete(it.id) }

            tablet.backup.restore(phone.exported())

            assertEquals(
                1,
                tablet.bookmarks.bookmarks
                    .first()
                    .size,
            )
        }

    @Test
    fun anImportKeepsWhatTheFileDoesNotCarry() =
        runTest {
            phone.fill()
            tablet.settings.completeTour(news = 1)
            tablet.settings.updateMemorization { it.copy(recitationIntroduced = true) }

            tablet.backup.restore(phone.exported())

            assertTrue(tablet.settings.tourCompleted.first())
            assertTrue(
                tablet.settings.memorization
                    .first()
                    .recitationIntroduced,
            )
        }

    @Test
    fun aFileMadeBeforeTheRecordStartsItFromItsPages() =
        runTest {
            phone.fill()
            tablet.hifz.update { it.copy(sweep = 9) }

            val file = phone.exported()
            tablet.backup.restore(file.copy(memorization = file.memorization.copy(hifz = null)))

            val record = tablet.hifz.record.first()
            assertEquals(0, record.sweep)
            assertEquals(MushafUnits.ofPage(42).map { it.id }, record.units.map { it.id })
        }

    @Test
    fun aFileMadeBeforeTheWirdLeavesTheDeviceItsOwn() =
        runTest {
            phone.fill()
            val read = WirdCommand.Read(day = 20_001, seconds = 90)
            tablet.wird.update { it.after(read, 20_001) }

            val file = phone.exported()
            tablet.backup.restore(file.copy(reading = file.reading.copy(wird = null)))

            assertEquals(
                listOf(20_001),
                tablet.wird.record
                    .first()
                    .days
                    .map { it.day },
            )
        }

    // The widget of iOS says all it counted on a day whenever the app opens.
    @Test
    fun aRestoredWirdDoesNotTakeInWhatTheWidgetToldBefore() =
        runTest {
            val taps = WirdCommand.Widget(day = 20_001, taps = WirdTaps(pages = 2))
            phone.wird.update { it.after(WirdCommand.Read(day = 20_001, seconds = 90), 20_001) }
            tablet.wird.update { it.after(taps, 20_001) }

            tablet.backup.restore(phone.exported())
            tablet.wird.update { it.after(taps, 20_001) }

            val day =
                tablet.wird.record
                    .first()
                    .days
                    .single()
            assertEquals(90 to 0, day.seconds to day.handPages)
        }

    @Test
    fun undoPutsBackWhatTheImportReplaced() =
        runTest {
            phone.fill()
            tablet.saved.save(AyahKey(1, 1), "ملاحظة الجهاز الآخر")
            val before = tablet.exported()
            assertFalse(tablet.backup.canUndo.first())

            tablet.backup.restore(phone.exported())
            assertTrue(tablet.backup.canUndo.first())
            tablet.backup.undo()

            assertEquals(before.copy(exportedAt = 0), tablet.exported().copy(exportedAt = 0))
            assertFalse(tablet.backup.canUndo.first())
        }

    @Test
    fun anImportOverOptionsThatCannotBeReadMeetsTheAccountAnew() =
        runTest {
            phone.fill()
            tablet.store.edit {
                it[MEMORIZATION] = "{broken"
                it[SYNC_RECORD] = "{}"
            }
            tablet.backup.restore(phone.exported())
            val stored = tablet.store.data.first()
            assertEquals("{broken", stored[MEMORIZATION_UNREADABLE])
            assertNull(stored[SYNC_RECORD])
        }

    @Test
    fun aForgottenUndoLeavesNothingOfTheReplacedData() =
        runTest {
            phone.fill()
            tablet.backup.restore(phone.exported())
            tablet.backup.forgetUndo()
            assertFalse(tablet.backup.canUndo.first())
            val now = tablet.exported()
            tablet.backup.undo()
            assertEquals(now.copy(exportedAt = 0), tablet.exported().copy(exportedAt = 0))
        }

    @Test
    fun aFailedImportChangesNothing() =
        runTest {
            phone.fill()
            tablet.saved.save(AyahKey(1, 1), "ملاحظة الجهاز الآخر")
            val before = tablet.exported()
            tablet.store.failures = 1

            assertFailsWith<BackupFailure> { tablet.backup.restore(phone.exported()) }

            assertEquals(before.copy(exportedAt = 0), tablet.exported().copy(exportedAt = 0))
            assertFalse(tablet.backup.canUndo.first())
        }

    @Test
    fun anImportThatCannotPutTheDataBackKeepsItForAnUndo() =
        runTest {
            phone.fill()
            tablet.saved.save(AyahKey(1, 1), "ملاحظة الجهاز الآخر")
            val before = tablet.exported()
            // The import's write and the write that would put the data back.
            tablet.store.failures = 2

            assertFailsWith<BackupFailure> { tablet.backup.restore(phone.exported()) }

            assertTrue(tablet.backup.canUndo.first())
            tablet.backup.undo()
            assertEquals(before.copy(exportedAt = 0), tablet.exported().copy(exportedAt = 0))
        }

    @Test
    fun aFailedUndoKeepsTheImportAndCanBeTriedAgain() =
        runTest {
            phone.fill()
            tablet.saved.save(AyahKey(1, 1), "ملاحظة الجهاز الآخر")
            val before = tablet.exported()
            tablet.backup.restore(phone.exported())
            val imported = tablet.exported()
            tablet.store.failures = 1

            assertFailsWith<BackupFailure> { tablet.backup.undo() }

            assertEquals(imported.copy(exportedAt = 0), tablet.exported().copy(exportedAt = 0))
            assertTrue(tablet.backup.canUndo.first())
            tablet.backup.undo()
            assertEquals(before.copy(exportedAt = 0), tablet.exported().copy(exportedAt = 0))
        }

    @Test
    fun anImportCutShortByTheAppDyingCanBeUndone() =
        runTest {
            phone.fill()
            tablet.saved.save(AyahKey(1, 1), "ملاحظة الجهاز الآخر")
            val before = tablet.backup.export()
            // What an import leaves when the app dies after staging the data it replaces and writing some rows.
            Files.writeString(Path.of(tablet.folder, "before-import.json.next"), before)
            tablet.saved.save(AyahKey(2, 2), "من الملف")
            val restarted = tablet.reopened()

            assertTrue(restarted.canUndo.first())
            restarted.undo()

            assertEquals(
                (decodeBackup(before) as BackupReading.Valid).backup.copy(exportedAt = 0),
                tablet.exported().copy(exportedAt = 0),
            )
        }

    @Test
    fun aPageIsWhiteOrCreamAndABackupCarriesWhich() =
        runTest {
            phone.settings.setWhiteBackground(true)
            phone.settings.setCreamBackground(true)
            assertFalse(phone.settings.whiteBackground.first())

            tablet.settings.setWhiteBackground(true)
            tablet.backup.restore(phone.exported())
            assertTrue(tablet.settings.creamBackground.first())
            assertFalse(tablet.settings.whiteBackground.first())

            tablet.settings.setWhiteBackground(true)
            assertFalse(tablet.settings.creamBackground.first())
        }

    @Test
    fun theLinesUnderSimilarPassagesReachTheOtherDevice() =
        runTest {
            phone.settings.setSimilarMarks(true)
            phone.settings.setSimilarEverywhere(true)
            tablet.backup.restore(phone.exported())
            assertTrue(tablet.settings.similarMarks.first())
            assertTrue(tablet.settings.similarEverywhere.first())
        }

    /** The file has a list of the themes of its own, and a theme missing from it would stop every export. */
    @Test
    fun everyThemeReachesTheOtherDevice() =
        runTest {
            for (style in OrnamentStyle.entries) {
                phone.settings.setOrnamentStyle(style)
                tablet.backup.restore(phone.exported())
                assertEquals(style, tablet.settings.ornamentStyle.first())
            }
        }

    /** The file has a list of the rules of its own too. */
    @Test
    fun everyTajweedRuleInFocusReachesTheOtherDevice() =
        runTest {
            for (focus in TajweedFocus.entries) {
                phone.settings.setTajweedFocus(focus)
                tablet.backup.restore(phone.exported())
                assertEquals(focus, tablet.settings.tajweedFocus.first())
            }
        }

    @Test
    fun aFileMadeBeforeTheVibrationTurnsItOnAsANewInstallHasIt() =
        runTest {
            phone.fill()
            val file = phone.exported()

            tablet.backup.restore(file.copy(memorization = file.memorization.copy(vibration = null)))
            assertTrue(
                tablet.settings.memorization
                    .first()
                    .vibration,
            )
        }

    @Test
    fun aFileMadeBeforeTheWhitePageBringsTheCreamOneUntilUndone() =
        runTest {
            phone.fill()
            tablet.settings.setWhiteBackground(true)
            val older = phone.exported().let { it.copy(display = it.display.copy(whiteBackground = null)) }

            tablet.backup.restore(older)
            assertFalse(tablet.settings.whiteBackground.first())

            tablet.backup.undo()
            assertTrue(tablet.settings.whiteBackground.first())
        }

    @Test
    fun theWebsSepiaOpensLight() =
        runTest {
            phone.fill()
            val web = phone.exported().let { it.copy(display = it.display.copy(theme = ThemeBackup.SEPIA)) }

            tablet.backup.restore(web)

            assertEquals(ThemeMode.LIGHT, tablet.settings.themeMode.first())
        }

    private class Device {
        val database = Room.inMemoryDatabaseBuilder<AyWaBayanDatabase>().buildAyWaBayanDatabase()
        val store = FailingStore()
        val settings = DataStoreSettingsRepository(store)
        val hifz = DataStoreHifzRepository(store)
        val wird = DataStoreWirdRepository(store)
        val bookmarks = RoomBookmarkRepository(database.bookmarkDao())
        private val mushaf = OnePageMushaf(42)
        val saved = RoomSavedAyahRepository(database.savedAyahDao(), mushaf)
        val annotations = RoomTafsirAnnotationRepository(database.tafsirAnnotationDao(), mushaf)
        val history = RoomReadingHistoryRepository(database.readingSessionDao())
        val folder: String = Files.createTempDirectory("backup").toString()
        val backup = reopened()

        /** The backup as the app makes it at its next launch, on the same database, settings and folder. */
        fun reopened() =
            LocalUserDataBackup(
                database = database,
                settings = store,
                pageOf = mushaf::pageOf,
                downloads = { DownloadsBackup(listOf("saadi"), listOf("husary")) },
                directory = { folder },
                platform = BackupPlatform.ANDROID,
                now = { 1_800_000_000_000 },
            )

        suspend fun exported() = (decodeBackup(backup.export()) as BackupReading.Valid).backup

        private val listened =
            ListeningPreferences(
                surah = 2,
                positions = mapOf(2 to 255),
                reciter = "husary",
                background = "INK",
                shuffle = "OFF",
                favoriteReciters = setOf("husary", "of-a-newer-version"),
                favoriteExcerpts = setOf("tvquran-707"),
            )

        suspend fun fill() {
            val (first, second) = bookmarks.bookmarks.first()
            bookmarks.edit(first.id, "ورد الفجر", BookmarkColor.RED)
            bookmarks.place(first.id, AyahKey(2, 255), "saadi")
            bookmarks.edit(second.id, null, BookmarkColor.PURPLE)
            saved.save(AyahKey(2, 255), null)
            saved.save(AyahKey(2, 255), "آية الكرسي")
            saved.save(AyahKey(2, 255), null, source = "@irab")
            annotations.save(
                null,
                AyahKey(2, 30),
                "saadi",
                AnnotationPassage(2, 1, "أي: ننزهك.", "أي:ننزهك.", "", ""),
                AnnotationColor.Benefit,
                "فائدة",
            )
            val session = history.begin(40)
            history.moveTo(session.id, 41)
            history.begin(10)
            settings.setLastPage(42)
            settings.setPageMode(PageMode.TAFSIR)
            settings.setThemeMode(ThemeMode.DARK)
            settings.setOrnamentStyle(OrnamentStyle.BLUE)
            settings.setWhiteBackground(true)
            settings.setTafsirSelection(listOf("saadi", "@irab"))
            settings.setTextMushafScale(1.25f)
            settings.updateMemorization {
                it
                    .copy(
                        tenths = 9,
                        marks = mapOf("2:255:3" to WordMark(42, MarkColor.GREEN)),
                        pages = mapOf(42 to PageResult(1_000, 128, 1, 0)),
                        hideNumbers = true,
                        teacher = true,
                        vibration = false,
                        reports = listOf(maddReport),
                    ).checking(setOf(CheckGroup.MADD))
            }
            val known = MushafUnits.ofPage(3).map { HifzKnown(it.id, HifzStrength.WEAK) }
            hifz.update {
                it.after(
                    HifzCommand.Begin(HifzPlan(HifzPath.MAINTAIN, minutes = 35), known),
                    today = 20_000,
                )
            }
            wird.update { it.after(WirdCommand.Read(day = 20_000, seconds = 600, pages = listOf(1, 2)), 20_000) }
            settings.updateSharing { it.copy(tafsir = "saadi", showAppName = false, link = false) }
            store.edit { it[booleanPreferencesKey("compact_spread")] = true }
            store.edit {
                it[LISTENING_PREFERENCES] = Json.encodeToString(listened)
                it.setRadio(RadioPreferences(favorites = setOf("saudi")))
            }
        }

        fun close() = database.close()
    }

    /** The settings in memory, with writes that fail on demand, as a full disk would. */
    private class FailingStore : DataStore<Preferences> {
        private val inner = InMemoryPreferencesDataStore()

        /** How many of the next writes fail. */
        var failures = 0

        override val data: Flow<Preferences> = inner.data

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            if (failures > 0) {
                failures--
                throw IOException("disk full")
            }
            return inner.updateData(transform)
        }
    }

    private companion object {
        val NONE = DownloadsBackup(emptyList(), emptyList())
        val maddReport =
            PracticeReport(
                timestamp = 1_000,
                first = "2:1",
                seconds = 60,
                ayahs = 5,
                hints = 0,
                warnings = listOf(ReportWarning("2:5", 6, "madd_natural", madd = "muttasil", held = 2)),
                ambiguous = emptyList(),
            )
    }
}
