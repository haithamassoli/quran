package com.haithamassoli.aywabayan.data.settings

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import app.cash.turbine.test
import com.haithamassoli.aywabayan.core.practice.CheckGroup
import com.haithamassoli.aywabayan.core.practice.CheckLevel
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DataStoreSettingsRepositoryTest {
    @Test
    fun volumeButtonsAreOnByDefaultAndRememberOptingOut() =
        runTest {
            val store = InMemoryPreferencesDataStore()
            val repository = DataStoreSettingsRepository(store)
            assertEquals(true, repository.volumeButtons.first())
            repository.setVolumeButtons(false)
            assertEquals(false, DataStoreSettingsRepository(store).volumeButtons.first())
            repository.setVolumeButtons(true)
            assertEquals(true, DataStoreSettingsRepository(store).volumeButtons.first())
        }

    @Test
    fun theChoicesOfAViewSurviveReopening() =
        runTest {
            val store = InMemoryPreferencesDataStore()
            val repository = DataStoreSettingsRepository(store)
            assertEquals(false, repository.verticalScroll.first())
            repository.setVerticalScroll(true)
            assertEquals(true, DataStoreSettingsRepository(store).verticalScroll.first())
            repository.setVerticalScroll(false)
            assertEquals(false, DataStoreSettingsRepository(store).verticalScroll.first())

            assertEquals(false, repository.compactSpread.first())
            repository.setCompactSpread(true)
            assertEquals(true, DataStoreSettingsRepository(store).compactSpread.first())
            repository.setCompactSpread(false)
            assertEquals(false, DataStoreSettingsRepository(store).compactSpread.first())

            assertEquals(false, repository.wirdByPrayer.first())
            repository.setWirdByPrayer(true)
            assertEquals(true, DataStoreSettingsRepository(store).wirdByPrayer.first())

            assertEquals(false, repository.barsIntroduced.first())
            repository.introduceBars()
            assertEquals(true, DataStoreSettingsRepository(store).barsIntroduced.first())
        }

    @Test
    fun theOrnamentStyleIsGreenUntilAnotherIsChosenAndSurvivesReopening() =
        runTest {
            val store = InMemoryPreferencesDataStore()
            assertEquals(OrnamentStyle.GREEN, DataStoreSettingsRepository(store).ornamentStyle.first())
            DataStoreSettingsRepository(store).setOrnamentStyle(OrnamentStyle.CLASSIC)
            assertEquals(OrnamentStyle.CLASSIC, DataStoreSettingsRepository(store).ornamentStyle.first())

            val unknown = preferencesOf(stringPreferencesKey("ornament_style") to "unknown")
            assertEquals(
                OrnamentStyle.GREEN,
                DataStoreSettingsRepository(InMemoryPreferencesDataStore(unknown)).ornamentStyle.first(),
            )
        }

    @Test
    fun theTajweedRuleInFocusSurvivesReopeningAndAnUnknownOneColoursThemAll() =
        runTest {
            val store = InMemoryPreferencesDataStore()
            assertEquals(TajweedFocus.ALL, DataStoreSettingsRepository(store).tajweedFocus.first())
            DataStoreSettingsRepository(store).setTajweedFocus(TajweedFocus.QALQALAH)
            assertEquals(TajweedFocus.QALQALAH, DataStoreSettingsRepository(store).tajweedFocus.first())

            val unknown = preferencesOf(stringPreferencesKey("tajweed_focus") to "unknown")
            assertEquals(
                TajweedFocus.ALL,
                DataStoreSettingsRepository(InMemoryPreferencesDataStore(unknown)).tajweedFocus.first(),
            )
        }

    @Test
    fun shareChoicesSurviveReopeningAndAnUnknownChoiceFallsBackToTheDefaults() =
        runTest {
            val store = InMemoryPreferencesDataStore()
            val repository = DataStoreSettingsRepository(store)
            assertEquals(SharePreferences(), repository.sharing.first())
            repository.updateSharing {
                it.copy(
                    format = ShareFormat.TEXT,
                    script = ShareScript.PARTIAL,
                    tafsir = "saadi",
                )
            }
            repository.updateSharing { it.copy(showAppName = false) }
            assertEquals(
                SharePreferences(ShareFormat.TEXT, ShareScript.PARTIAL, "saadi", showAppName = false),
                DataStoreSettingsRepository(store).sharing.first(),
            )

            val unknown = preferencesOf(stringPreferencesKey("sharing") to """{"format":"VIDEO"}""")
            assertEquals(
                SharePreferences(),
                DataStoreSettingsRepository(InMemoryPreferencesDataStore(unknown)).sharing.first(),
            )
        }

    @Test
    fun theReviewPromptRecordSurvivesReopeningAndADamagedOneStartsAgain() =
        runTest {
            val store = InMemoryPreferencesDataStore()
            DataStoreSettingsRepository(store).updateReviewPrompt {
                it.copy(firstDay = 20_000, lastDay = 20_010, activeDays = 6, askedDay = 20_010)
            }
            assertEquals(
                ReviewPromptRecord(firstDay = 20_000, lastDay = 20_010, activeDays = 6, askedDay = 20_010),
                DataStoreSettingsRepository(store).reviewPrompt.first(),
            )

            val damaged = preferencesOf(stringPreferencesKey("review_prompt") to """{"activeDays":"many"}""")
            assertEquals(
                ReviewPromptRecord(),
                DataStoreSettingsRepository(InMemoryPreferencesDataStore(damaged)).reviewPrompt.first(),
            )
        }

    @Test
    fun practiceSettingsAndMarksSurviveReopening() =
        runTest {
            val store = InMemoryPreferencesDataStore()
            val repository = DataStoreSettingsRepository(store)
            assertEquals(MemorizationPreferences(), repository.memorization.first())
            val value = MemorizationPreferences(9, mapOf("1:1:2" to WordMark(1, MarkColor.BLUE)))
            assertEquals(true, repository.keepAwake.first())
            repository.setKeepAwake(false)
            repository.setMemorization(value, MemorizationPreferences())
            assertEquals(false, DataStoreSettingsRepository(store).keepAwake.first())
            assertEquals(value, DataStoreSettingsRepository(store).memorization.first())
        }

    /** The reader reads them before it opens on a page: a wait would show that page a frame or two later. */
    @Test
    fun practiceThatWasReadBeforeIsThereWithinTheCall() =
        runTest {
            val fresh = DataStoreSettingsRepository(InMemoryPreferencesDataStore())
            assertEquals(MemorizationPreferences(), practiceNow(fresh))

            val stored = preferencesOf(stringPreferencesKey("memorization") to """{"tenths":8}""")
            val repository = DataStoreSettingsRepository(InMemoryPreferencesDataStore(stored))
            assertNull(practiceNow(repository), "a text is read on another thread")
            repository.memorization.first()
            repository.setBackgroundListening(true)
            assertEquals(MemorizationPreferences(tenths = 8, backgroundListening = true), practiceNow(repository))
        }

    /** What a caller gets that does not wait; `null` when it would have to. */
    private fun TestScope.practiceNow(repository: SettingsRepository): MemorizationPreferences? {
        var practice: MemorizationPreferences? = null
        launch(start = CoroutineStart.UNDISPATCHED) { practice = repository.memorization.first() }.cancel()
        return practice
    }

    @Test
    fun editingMarksPreservesThePreviousScreenPreference() =
        runTest {
            val key = stringPreferencesKey("memorization")
            val old = """{"keepAwake":false,"introduced":true,"tenths":15}"""
            val store = InMemoryPreferencesDataStore(preferencesOf(key to old))
            val repository = DataStoreSettingsRepository(store)
            assertEquals(false, repository.keepAwake.first())
            val practice = repository.memorization.first()
            assertEquals(15, practice.tenths)
            assertEquals(false, repository.tourCompleted.first())
            repository.setMemorization(practice.copy(tenths = 8), practice)
            assertEquals(false, DataStoreSettingsRepository(store).keepAwake.first())
        }

    @Test
    fun updatingOnePracticeSettingKeepsTheMarks() =
        runTest {
            val store = InMemoryPreferencesDataStore()
            val repository = DataStoreSettingsRepository(store)
            val marks = mapOf("2:255:3" to WordMark(42, MarkColor.GREEN))
            repository.setMemorization(MemorizationPreferences(marks = marks), MemorizationPreferences())
            repository.updateMemorization { it.copy(byWord = true, defaultColor = MarkColor.BLUE) }
            val stored = DataStoreSettingsRepository(store).memorization.first()
            assertEquals(marks, stored.marks)
            assertEquals(true, stored.byWord)
            assertEquals(MarkColor.BLUE, stored.defaultColor)
        }

    @Test
    fun savingAnExerciseKeepsWhatASyncBroughtMeanwhile() =
        runTest {
            val repository = DataStoreSettingsRepository(InMemoryPreferencesDataStore())
            val mark = WordMark(1, MarkColor.BLUE)
            val from = MemorizationPreferences(marks = mapOf("1:1:1" to mark, "1:1:2" to mark))
            repository.setMemorization(from, MemorizationPreferences())
            repository.updateMemorization { it.copy(marks = it.marks + ("2:1:1" to mark)) }

            repository.setMemorization(from.copy(tenths = 4, marks = mapOf("1:1:2" to mark, "1:1:3" to mark)), from)
            val stored = repository.memorization.first()
            assertEquals(setOf("1:1:2", "1:1:3", "2:1:1"), stored.marks.keys)
            assertEquals(4, stored.tenths)
        }

    @Test
    fun theOldPronunciationSwitchBecomesALevelAndAnUnknownGroupCostsNothing() {
        assertEquals(CheckLevel.STRICT.groups, decodePractice("""{"pronunciation":true}""").checkGroups)
        assertEquals(CheckLevel.EASY.groups, decodePractice("""{"tenths":8}""").checkGroups)
        val later = decodePractice("""{"tenths":8,"checks":["madd","later"]}""")
        assertEquals(8 to setOf(CheckGroup.MADD), later.tenths to later.checkGroups)
    }

    @Test
    fun listeningWithThePhoneLockedStaysOutOfTheFileTheSystemBacksUp() =
        runTest {
            val store = InMemoryPreferencesDataStore()
            val device = InMemoryPreferencesDataStore()
            val repository = DataStoreSettingsRepository(store, device)
            repository.setBackgroundListening(true)
            repository.updateMemorization { it.copy(teacher = true) }
            val stored = DataStoreSettingsRepository(store, device).memorization.first()
            assertEquals(true, stored.backgroundListening)

            val restored = DataStoreSettingsRepository(store, InMemoryPreferencesDataStore()).memorization.first()
            assertEquals(stored.copy(backgroundListening = false), restored)

            // An exercise saves all it holds, and may not have heard yet that the reader took the consent back.
            repository.setBackgroundListening(false)
            repository.setMemorization(stored, stored)
            assertEquals(false, repository.memorization.first().backgroundListening)
        }

    @Test
    fun doNotDisturbIsOffAtFirstAndStaysOnThisDevice() =
        runTest {
            val store = InMemoryPreferencesDataStore()
            val device = InMemoryPreferencesDataStore()
            val repository = DataStoreSettingsRepository(store, device)
            assertEquals(false, repository.doNotDisturb.first())
            repository.setDoNotDisturb(true)
            assertEquals(true, DataStoreSettingsRepository(store, device).doNotDisturb.first())
            // Another device has the settings of a backup, not the system's permission.
            assertEquals(
                false,
                DataStoreSettingsRepository(store, InMemoryPreferencesDataStore()).doNotDisturb.first(),
            )
        }

    @Test
    fun completingTheAppTourSurvivesRestartAndKeepsLegacyMarks() =
        runTest {
            val old = """{"introduced":true,"marks":{"1:1:2":{"page":1,"color":"BLUE"}}}"""
            val store = InMemoryPreferencesDataStore(preferencesOf(stringPreferencesKey("memorization") to old))
            val repository = DataStoreSettingsRepository(store)
            assertEquals(false, repository.tourCompleted.first())
            repository.completeTour(news = 2)
            repository.updateMemorization { it.copy(byWord = true) }
            val reopened = DataStoreSettingsRepository(store)
            assertEquals(true, reopened.tourCompleted.first())
            // Written with the tour: a new reader is not told of what the tour has just shown.
            assertEquals(2, reopened.newsSeen.first())
            assertEquals(WordMark(1, MarkColor.BLUE), reopened.memorization.first().marks["1:1:2"])
        }

    private val themeKey = stringPreferencesKey("theme_mode")

    @Test
    fun themeDefaultsToSystem() =
        runTest {
            val repository = DataStoreSettingsRepository(InMemoryPreferencesDataStore())

            assertEquals(ThemeMode.SYSTEM, repository.themeMode.first())
        }

    @Test
    fun setThemeModeIsReadBack() =
        runTest {
            val repository = DataStoreSettingsRepository(InMemoryPreferencesDataStore())

            for (mode in ThemeMode.entries) {
                repository.setThemeMode(mode)
                assertEquals(mode, repository.themeMode.first())
            }
        }

    @Test
    fun themeIsStoredUnderItsStableId() =
        runTest {
            val dataStore = InMemoryPreferencesDataStore()
            DataStoreSettingsRepository(dataStore).setThemeMode(ThemeMode.DARK)

            assertEquals("dark", dataStore.data.first()[themeKey])
        }

    @Test
    fun aStoredThemeSurvivesANewRepositoryInstance() =
        runTest {
            val dataStore = InMemoryPreferencesDataStore(preferencesOf(themeKey to "dark"))

            assertEquals(ThemeMode.DARK, DataStoreSettingsRepository(dataStore).themeMode.first())
        }

    @Test
    fun anUnknownStoredValueFallsBackToTheDefault() =
        runTest {
            val dataStore = InMemoryPreferencesDataStore(preferencesOf(themeKey to "neon"))

            assertEquals(ThemeMode.SYSTEM, DataStoreSettingsRepository(dataStore).themeMode.first())
        }

    @Test
    fun anUnreadableStoreFallsBackToTheDefault() =
        runTest {
            val repository = DataStoreSettingsRepository(InMemoryPreferencesDataStore(failReads = true))

            assertEquals(ThemeMode.SYSTEM, repository.themeMode.first())
        }

    @Test
    fun themeModeEmitsOnlyWhenTheValueChanges() =
        runTest {
            val repository = DataStoreSettingsRepository(InMemoryPreferencesDataStore())

            repository.themeMode.test {
                assertEquals(ThemeMode.SYSTEM, awaitItem())
                repository.setThemeMode(ThemeMode.DARK)
                assertEquals(ThemeMode.DARK, awaitItem())
                repository.setThemeMode(ThemeMode.DARK)
                expectNoEvents()
                repository.setThemeMode(ThemeMode.LIGHT)
                assertEquals(ThemeMode.LIGHT, awaitItem())
            }
        }

    @Test
    fun remembersTajweedAndUpgradesTheOldTafsirSwitch() =
        runTest {
            val store = InMemoryPreferencesDataStore(preferencesOf(booleanPreferencesKey("tafsir_mode") to true))
            val repository = DataStoreSettingsRepository(store)
            assertEquals(PageMode.READING, DataStoreSettingsRepository(InMemoryPreferencesDataStore()).pageMode.first())
            assertEquals(PageMode.TAFSIR, repository.pageMode.first())
            repository.setPageMode(PageMode.TAJWEED)
            assertEquals(PageMode.TAJWEED, DataStoreSettingsRepository(store).pageMode.first())
            repository.setPageMode(PageMode.READING)
            assertEquals(PageMode.READING, DataStoreSettingsRepository(store).pageMode.first())
        }

    @Test
    fun tafsirSelectionIsNullUntilChosenAndKeepsItsOrder() =
        runTest {
            val repository = DataStoreSettingsRepository(InMemoryPreferencesDataStore())

            assertEquals(null, repository.tafsirSelection.first())
            repository.setTafsirSelection(listOf("saadi", "@irab", "mokhtasar"))
            assertEquals(listOf("saadi", "@irab", "mokhtasar"), repository.tafsirSelection.first())
        }

    @Test
    fun anEmptyTafsirSelectionIsStoredAsChosen() =
        runTest {
            val repository = DataStoreSettingsRepository(InMemoryPreferencesDataStore())

            repository.setTafsirSelection(emptyList())

            assertEquals(emptyList(), repository.tafsirSelection.first())
        }

    @Test
    fun theFormerQuranTextOfTheTafsirModeOpensTheTextMushafUntilTheModeChanges() =
        runTest {
            val quranTextOnly = booleanPreferencesKey("quran_text_only")
            val store =
                InMemoryPreferencesDataStore(
                    preferencesOf(stringPreferencesKey("page_mode") to "TAFSIR", quranTextOnly to true),
                )
            val repository = DataStoreSettingsRepository(store)
            assertEquals(PageMode.TEXT, repository.pageMode.first())

            repository.setPageMode(PageMode.TAFSIR)

            assertEquals(PageMode.TAFSIR, DataStoreSettingsRepository(store).pageMode.first())
        }

    @Test
    fun theFormerQuranTextOutsideTheTafsirModeLeavesTheModeAlone() =
        runTest {
            val store =
                InMemoryPreferencesDataStore(
                    preferencesOf(
                        stringPreferencesKey("page_mode") to "TAJWEED",
                        booleanPreferencesKey("quran_text_only") to true,
                    ),
                )

            assertEquals(PageMode.TAJWEED, DataStoreSettingsRepository(store).pageMode.first())
        }

    @Test
    fun textScalesStartAtOneAndAreKeptApart() =
        runTest {
            val store = InMemoryPreferencesDataStore()
            val repository = DataStoreSettingsRepository(store)
            assertEquals(1f, repository.textMushafScale.first())
            assertEquals(1f, repository.tafsirTextScale.first())

            repository.setTextMushafScale(1.6f)
            repository.setTafsirTextScale(0.9f)

            val reopened = DataStoreSettingsRepository(store)
            assertEquals(1.6f, reopened.textMushafScale.first())
            assertEquals(0.9f, reopened.tafsirTextScale.first())
        }

    @Test
    fun pinchTipsAreSeenOnePerMode() =
        runTest {
            val store = InMemoryPreferencesDataStore()
            val repository = DataStoreSettingsRepository(store)
            assertEquals(emptySet(), repository.pinchTipsSeen.first())

            repository.markPinchTipSeen(PageMode.TEXT)
            repository.markPinchTipSeen(PageMode.TEXT)
            repository.markPinchTipSeen(PageMode.TAFSIR)

            assertEquals(
                setOf(PageMode.TEXT, PageMode.TAFSIR),
                DataStoreSettingsRepository(store).pinchTipsSeen.first(),
            )
        }

    @Test
    fun theStudyTipIsSeenOnceAndApartFromThePinchTips() =
        runTest {
            val store = InMemoryPreferencesDataStore()
            val repository = DataStoreSettingsRepository(store)
            assertEquals(false, repository.studyTipSeen.first())

            repository.markPinchTipSeen(PageMode.TEXT)
            assertEquals(false, repository.studyTipSeen.first())

            repository.markStudyTipSeen()
            val reopened = DataStoreSettingsRepository(store)
            assertEquals(true, reopened.studyTipSeen.first())
            assertEquals(setOf(PageMode.TEXT), reopened.pinchTipsSeen.first())
        }
}
