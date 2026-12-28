package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.data.saved.SavedAyah
import com.haithamassoli.aywabayan.data.settings.MarkColor
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.data.settings.PageMode
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.data.settings.TajweedFocus
import com.haithamassoli.aywabayan.data.settings.WordMark
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import com.haithamassoli.aywabayan.ui.reader.rendering.SavedMark
import com.haithamassoli.aywabayan.ui.similar.SimilarTables
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository.Companion.BLUE_ID
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository.Companion.GREEN_ID
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository.Companion.RED_ID
import com.haithamassoli.aywabayan.ui.testing.FakeHifzRepository
import com.haithamassoli.aywabayan.ui.testing.FakeReaderMushafRepository
import com.haithamassoli.aywabayan.ui.testing.FakeReadingHistoryRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSavedAyahRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
internal class ReaderViewModelTest : MainDispatcherTest() {
    private val mushaf = FakeReaderMushafRepository()
    private val bookmarks = FakeBookmarkRepository()
    private val settings = FakeSettingsRepository()
    private val history = FakeReadingHistoryRepository()

    private val saved = FakeSavedAyahRepository()

    private fun viewModel(settings: SettingsRepository = this.settings) =
        ReaderViewModel(
            mushaf,
            bookmarks,
            saved,
            settings,
            history,
            FakeHifzRepository(),
            SimilarTables(logger),
            logger,
        )

    private val words = listOf(1, 2).map { WordRef(AyahKey(1, 1), it) }

    /** The exercise on page 1, which takes in what changes elsewhere as the page on the screen does. */
    private fun TestScope.practiceOf(viewModel: ReaderViewModel): Memorization =
        viewModel.practiceSessions.of(1, words).also { practice ->
            backgroundScope.launch(Dispatchers.Main) { viewModel.practiceChanges.collect(practice::adopt) }
        }

    /** Answers with what is stored, and tells of a change only when the test sends it. Writes once [writing] ended. */
    private inner class SlowStore(
        private val sent: Flow<MemorizationPreferences>,
        val writing: Job? = null,
    ) : SettingsRepository by settings {
        override val memorization =
            flow {
                emit(settings.memorization.value)
                emitAll(sent)
            }

        override suspend fun updateMemorization(transform: (MemorizationPreferences) -> MemorizationPreferences) {
            writing?.join()
            settings.updateMemorization(transform)
        }
    }

    @Test
    fun opensTheLastReadPage() =
        runTest {
            settings.lastPageState.value = 77
            assertEquals(77, viewModel().startPage.value)
        }

    @Test
    fun opensPageOneOnFirstLaunchOrForInvalidPages() =
        runTest {
            assertEquals(1, viewModel().startPage.value)
            settings.lastPageState.value = 0
            assertEquals(1, viewModel().startPage.value)
        }

    @Test
    fun savesTheLastPageOnceThePagerRests() =
        runTest {
            val viewModel = viewModel()
            viewModel.onPageSettled(3)
            viewModel.onPageSettled(4)
            viewModel.onPageSettled(5)
            advanceTimeBy(ReaderViewModel.LAST_PAGE_SAVE_DELAY - 1.milliseconds)
            assertNull(settings.lastPageState.value)

            advanceTimeBy(ReaderViewModel.LAST_PAGE_SAVE_DELAY)
            assertEquals(5, settings.lastPageState.value)
        }

    /** Otherwise signing in on a new phone would send every other device of the account back to page 1. */
    @Test
    fun thePageANewInstallOpensOnIsNoPlaceUntilTheReaderComesBackToIt() =
        runTest {
            val viewModel = viewModel()
            viewModel.onPageSettled(1)
            advanceTimeBy(ReaderViewModel.LAST_PAGE_SAVE_DELAY * 2)
            assertNull(settings.lastPageState.value)

            viewModel.onPageSettled(2)
            advanceTimeBy(ReaderViewModel.LAST_PAGE_SAVE_DELAY * 2)
            viewModel.onPageSettled(1)
            advanceTimeBy(ReaderViewModel.LAST_PAGE_SAVE_DELAY * 2)
            assertEquals(1, settings.lastPageState.value)
        }

    @Test
    fun recordsTheReadingHistoryWithTheJumps() =
        runTest {
            val viewModel = viewModel()
            viewModel.onPageSettled(272)
            advanceTimeBy(ReaderViewModel.LAST_PAGE_SAVE_DELAY * 2)
            viewModel.onPageSettled(273)
            advanceTimeBy(ReaderViewModel.LAST_PAGE_SAVE_DELAY * 2)
            viewModel.onJump(502)
            viewModel.onPageSettled(502)
            advanceTimeBy(ReaderViewModel.LAST_PAGE_SAVE_DELAY * 2)

            assertEquals(listOf(502 to 502, 272 to 273), history.all.map { it.startPage to it.page })
        }

    /** The passage of «استمع وردّد» turns pages by itself, and the reader comes back to where they were. */
    @Test
    fun aPageVisitedForTheListeningIsNoPlaceUnlessTheReaderStays() =
        runTest {
            val viewModel = viewModel()

            suspend fun rest(page: Int) {
                viewModel.onPageSettled(page)
                advanceTimeBy(ReaderViewModel.LAST_PAGE_SAVE_DELAY * 2)
            }
            rest(272)
            val sessions = viewModel.practiceSessions
            val exercise = sessions.of(272, words)
            sessions.listen.begin(exercise, lesson = Passage(2, 1, 1))
            viewModel.onJump(2)
            rest(2)
            assertEquals(272, settings.lastPageState.value)
            sessions.listen.close(sessions.of(2, emptyList()))
            rest(272)
            sessions.listen.returning = null
            rest(273)
            assertEquals(listOf(272 to 273), history.all.map { it.startPage to it.page })

            sessions.listen.begin(sessions.of(273, words), lesson = Passage(2, 1, 1))
            rest(2)
            sessions.listen.leave()
            advanceTimeBy(ReaderViewModel.LAST_PAGE_SAVE_DELAY * 2)
            assertEquals(2, settings.lastPageState.value)
            assertEquals(listOf(2 to 2, 272 to 273), history.all.map { it.startPage to it.page })
        }

    @Test
    fun aHistoryThatCannotBeWrittenDoesNotStopTheLastPage() =
        runTest {
            history.failing = true
            val viewModel = viewModel()
            viewModel.onPageSettled(9)
            advanceTimeBy(ReaderViewModel.LAST_PAGE_SAVE_DELAY * 2)
            viewModel.onPageSettled(10)
            advanceTimeBy(ReaderViewModel.LAST_PAGE_SAVE_DELAY * 2)

            assertEquals(10, settings.lastPageState.value)
        }

    @Test
    fun ignoresInvalidSettledPages() =
        runTest {
            val viewModel = viewModel()
            viewModel.onPageSettled(0)
            advanceTimeBy(ReaderViewModel.LAST_PAGE_SAVE_DELAY * 2)
            assertNull(settings.lastPageState.value)
        }

    @Test
    fun barsHideAfterTheFirstPageAppears() =
        runTest {
            val viewModel = viewModel()
            assertEquals(1, viewModel.startPage.value)
            advanceTimeBy(ReaderViewModel.BARS_AUTO_HIDE_DELAY - 1.milliseconds)
            assertTrue(viewModel.barsVisible.value, "the bars greet the reader first")

            advanceTimeBy(2.milliseconds)
            runCurrent()
            assertFalse(viewModel.barsVisible.value)
        }

    @Test
    fun theControlsOfAReopenedMemorizationStay() =
        runTest {
            val viewModel = viewModel()
            viewModel.setBarsVisible(true)
            advanceTimeBy(ReaderViewModel.BARS_AUTO_HIDE_DELAY * 2)
            assertTrue(viewModel.barsVisible.value)
        }

    @Test
    fun barsStayUntilTheReaderHasHiddenThemOnce() =
        runTest {
            settings.barsIntroduced.value = false
            val viewModel = viewModel()
            advanceTimeBy(ReaderViewModel.BARS_AUTO_HIDE_DELAY * 10)
            assertTrue(viewModel.barsVisible.value)
            assertFalse(settings.barsIntroduced.value)

            viewModel.toggleBars()
            assertFalse(viewModel.barsVisible.value)
            runCurrent()
            assertTrue(settings.barsIntroduced.value)
        }

    @Test
    fun theStudyTipShowsUntilClosedAndNeverAgain() =
        runTest {
            val viewModel = viewModel()
            runCurrent()
            assertTrue(viewModel.studyTip.pending.value)

            viewModel.studyTip.close()
            assertFalse(viewModel.studyTip.pending.value)
            runCurrent()
            assertTrue(settings.studyTipSeen.value)
            assertFalse(viewModel().studyTip.pending.value)
        }

    @Test
    fun aSeenStudyTipNeverShows() =
        runTest {
            settings.studyTipSeen.value = true
            val viewModel = viewModel()
            runCurrent()
            assertFalse(viewModel.studyTip.pending.value)
        }

    @Test
    fun aSelectionFromThePageRetiresTheStudyTip() =
        runTest {
            val viewModel = viewModel()
            runCurrent()
            // The tafsir list's long press is not the page's gesture.
            viewModel.select(PageSelection(10, PageHit.Ayah(AyahKey(2, 62))))
            runCurrent()
            assertTrue(viewModel.studyTip.pending.value)

            val word = PageSelection(10, PageHit.Word(WordRef(AyahKey(2, 62), 3)))
            viewModel.select(word, fromPage = true)
            assertEquals(word, viewModel.selection.value)
            assertFalse(viewModel.studyTip.pending.value)
            runCurrent()
            assertTrue(settings.studyTipSeen.value)
        }

    @Test
    fun aTapOnANumberRetiresTheStudyTipToo() =
        runTest {
            val viewModel = viewModel()
            runCurrent()
            viewModel.select(PageSelection(10, PageHit.Ayah(AyahKey(2, 62))), fromPage = true)
            runCurrent()
            assertFalse(viewModel.studyTip.pending.value)
            assertTrue(settings.studyTipSeen.value)
        }

    @Test
    fun followsTheBookmarkColours() =
        runTest {
            val viewModel = viewModel()
            assertEquals(emptyMap(), viewModel.bookmarkColors.value)

            bookmarks.place(RED_ID, AyahKey(2, 63))
            bookmarks.place(BLUE_ID, AyahKey(2, 64))
            assertEquals(
                mapOf(AyahKey(2, 63) to BookmarkColor.RED, AyahKey(2, 64) to BookmarkColor.BLUE),
                viewModel.bookmarkColors.value,
            )

            // Two bookmarks on one ayah: the one placed last is drawn.
            bookmarks.place(GREEN_ID, AyahKey(2, 64))
            bookmarks.unplace(RED_ID)
            assertEquals(mapOf(AyahKey(2, 64) to BookmarkColor.GREEN), viewModel.bookmarkColors.value)

            // Recolouring a placed bookmark recolours its ayah.
            bookmarks.edit(GREEN_ID, null, BookmarkColor.PURPLE)
            assertEquals(mapOf(AyahKey(2, 64) to BookmarkColor.PURPLE), viewModel.bookmarkColors.value)
        }

    @Test
    fun followsTheSavedAyahs() =
        runTest {
            val viewModel = viewModel()
            assertEquals(emptyMap(), viewModel.savedMarks.value)

            val time = Instant.fromEpochMilliseconds(0)
            saved.entries.value =
                listOf(
                    SavedAyah(AyahKey(18, 36), page = 298, updatedAt = time, note = null),
                    SavedAyah(AyahKey(18, 38), page = 298, updatedAt = time, note = null),
                    SavedAyah(AyahKey(18, 36), page = 298, updatedAt = time, note = "تدبر"),
                )
            // An ayah that is both a favorite and noted shows its note.
            assertEquals(
                mapOf(AyahKey(18, 36) to SavedMark.NOTE, AyahKey(18, 38) to SavedMark.FAVORITE),
                viewModel.savedMarks.value,
            )

            saved.entries.value = emptyList()
            assertEquals(emptyMap(), viewModel.savedMarks.value)
        }

    @Test
    fun aTapBeforeTheAutoHideWins() =
        runTest {
            val viewModel = viewModel()
            viewModel.toggleBars()
            assertFalse(viewModel.barsVisible.value)
            viewModel.toggleBars()
            advanceTimeBy(ReaderViewModel.BARS_AUTO_HIDE_DELAY * 2)
            assertTrue(viewModel.barsVisible.value)
        }

    @Test
    fun selectionIsClearedOnDismiss() =
        runTest {
            val viewModel = viewModel()
            val selection = PageSelection(page = 10, hit = PageHit.Ayah(AyahKey(2, 63)))
            viewModel.select(selection)
            assertEquals(selection, viewModel.selection.value)
            viewModel.clearSelection()
            assertNull(viewModel.selection.value)
        }

    @Test
    fun followsTheTopicSectionsSetting() =
        runTest {
            val viewModel = viewModel()
            assertFalse(viewModel.topicSections.value)
            settings.topicSectionsState.value = true
            assertTrue(viewModel.topicSections.value)
        }

    @Test
    fun loadsAPageWithTheSurahNamesOfItsHeader() =
        runTest {
            mushaf.headerSurahs[604] = listOf(112, 113)
            val page = viewModel().pages.load(604)
            assertEquals(604, page?.page?.number)
            assertEquals("الإخلاص الفلق", page?.surahNames)
        }

    @Test
    fun aLoadedPageIsCachedForTheNextComposition() =
        runTest {
            val viewModel = viewModel()
            assertNull(viewModel.pages.cached(604))
            val page = viewModel.pages.load(604)
            assertSame(page, viewModel.pages.cached(604))
            assertSame(page, viewModel.pages.load(604))
        }

    @Test
    fun aBrokenPageIsNotCached() =
        runTest {
            mushaf.failingPages += 9
            val viewModel = viewModel()
            viewModel.pages.load(9)
            assertNull(viewModel.pages.cached(9))
        }

    @Test
    fun readsThePageGuideForTheSlider() =
        runTest {
            val guide = viewModel().pageGuide.value
            assertEquals(listOf("البقرة", "الإخلاص", "الفلق"), guide?.surahsOn(1)?.map { it.nameArabic })
            assertEquals(1, guide?.juzOf(1))
        }

    @Test
    fun anUnreadableIndexLeavesTheSliderWithoutAGuide() =
        runTest {
            mushaf.failingIndexes = true
            assertNull(viewModel().pageGuide.value)
        }

    @Test
    fun aBrokenPageLoadsAsNull() =
        runTest {
            mushaf.failingPages += 9
            assertNull(viewModel().pages.load(9))
        }

    @Test
    fun aFoundAyahStaysHighlightedOnItsPageOnly() =
        runTest {
            val viewModel = viewModel()
            viewModel.showFoundAyah(42, AyahKey(2, 255))
            viewModel.onPageSettled(42)
            assertEquals(PageSelection(42, PageHit.Ayah(AyahKey(2, 255))), viewModel.foundAyah.value)
            // Hidden, so that the bars cover none of the page.
            assertFalse(viewModel.barsVisible.value)

            viewModel.onPageSettled(43)
            assertNull(viewModel.foundAyah.value)
        }

    @Test
    fun aTapOrALongPressClearsTheFoundAyah() =
        runTest {
            val viewModel = viewModel()
            viewModel.showFoundAyah(42, AyahKey(2, 255))
            viewModel.toggleBars()
            assertNull(viewModel.foundAyah.value)

            viewModel.showFoundAyah(42, AyahKey(2, 255))
            viewModel.select(PageSelection(42, PageHit.Ayah(AyahKey(2, 256))))
            assertNull(viewModel.foundAyah.value)
        }

    @Test
    fun remembersReadingViewsAndShowsTheBarsAfterSwitching() =
        runTest {
            val viewModel = viewModel()
            assertEquals(PageMode.READING, viewModel.pageMode.value)
            advanceTimeBy(ReaderViewModel.BARS_AUTO_HIDE_DELAY * 2)
            assertFalse(viewModel.barsVisible.value)

            for (mode in listOf(PageMode.TAFSIR, PageMode.TAJWEED, PageMode.READING)) {
                viewModel.setPageMode(mode)
                assertEquals(mode, viewModel.pageMode.value)
                assertEquals(mode, settings.pageMode.value)
                assertTrue(viewModel.barsVisible.value)
                assertEquals(mode, viewModel().pageMode.value)
            }
        }

    @Test
    fun theModeOfALinkIsForThisVisitUntilTheReaderChoosesIt() =
        runTest {
            settings.setPageMode(PageMode.TEXT)
            val viewModel = viewModel()
            viewModel.lendPageMode(PageMode.TAFSIR)
            assertEquals(PageMode.TAFSIR, viewModel.pageMode.value)
            assertEquals(PageMode.TEXT, viewModel().pageMode.value)

            // The next link asks for no mode, after another one that did.
            viewModel.lendPageMode(PageMode.TAJWEED)
            viewModel.lendPageMode(null)
            assertEquals(PageMode.TEXT, viewModel.pageMode.value)

            viewModel.lendPageMode(PageMode.TAFSIR)
            viewModel.setPageMode(PageMode.TAFSIR)
            assertEquals(PageMode.TAFSIR, viewModel().pageMode.value)
        }

    /** Read before the first page: colouring every rule first would build a font for nothing and show it for a blink. */
    @Test
    fun theTajweedRuleInFocusIsKnownWhenTheFirstPageLoads() =
        runTest {
            viewModel().setTajweedFocus(TajweedFocus.QALQALAH)
            runCurrent()

            val next = viewModel()
            assertEquals(1, next.startPage.value)
            assertEquals(TajweedFocus.QALQALAH, next.tajweedFocus.value)
        }

    /** The store works on other threads: what it sends for one mark may arrive after the next one is written. */
    @Test
    fun whatTheStoreSendsLateDoesNotUndoANewerMark() =
        runTest {
            val sent = MutableSharedFlow<MemorizationPreferences>()
            val viewModel = viewModel(SlowStore(sent))
            val practice = practiceOf(viewModel)
            practice.marks.toggle(words.first())
            val older = settings.memorization.value
            practice.marks.toggle(words.last())
            sent.emit(older)
            assertEquals(words, words.filter { practice.marks.color(it) != null })

            settings.updateMemorization { it.copy(defaultColor = MarkColor.BLUE) }
            sent.emit(settings.memorization.value)
            assertEquals(MarkColor.BLUE, practice.options.defaultColor)
            assertEquals(words, words.filter { practice.marks.color(it) != null })
        }

    @Test
    fun aMarkOfAnotherDeviceThatComesWhileOneIsWrittenShowsBesideIt() =
        runTest {
            val sent = MutableSharedFlow<MemorizationPreferences>()
            val store = SlowStore(sent, writing = Job())
            val viewModel = viewModel(store)
            val practice = practiceOf(viewModel)
            practice.marks.toggle(words.first())
            settings.updateMemorization {
                it.copy(marks = mapOf(words.last().toString() to WordMark(1, MarkColor.GREEN)))
            }
            sent.emit(settings.memorization.value)
            assertEquals(MarkColor.ORANGE, practice.marks.color(words.first()))

            store.writing?.cancel()
            assertEquals(listOf(MarkColor.ORANGE, MarkColor.GREEN), words.map(practice.marks::color))
        }

    @Test
    fun theNextLaunchOpensInMemorizationUntilItEnds() =
        runTest {
            assertFalse(viewModel().openPractice.reopen)
            viewModel().openPractice.session.onChange(true)
            assertTrue(viewModel().openPractice.reopen)
            assertEquals(PageMode.READING, viewModel().pageMode.value)
            viewModel().openPractice.session.onChange(false)
            assertFalse(viewModel().openPractice.reopen)
        }
}
