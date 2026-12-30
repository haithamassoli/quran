package com.haithamassoli.aywabayan.ui.study.panel

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.ui.study.StudySession
import com.haithamassoli.aywabayan.ui.testing.FakeDownloadedTafsirRepository
import com.haithamassoli.aywabayan.ui.testing.FakeMushafRepository
import com.haithamassoli.aywabayan.ui.testing.FakeStudyRepository
import com.haithamassoli.aywabayan.ui.testing.FakeWordAudioPlayer
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import com.haithamassoli.aywabayan.ui.testing.testAyahWords
import com.haithamassoli.aywabayan.ui.testing.testBook
import com.haithamassoli.aywabayan.ui.testing.testSurahStudy
import com.haithamassoli.aywabayan.ui.testing.testWordStudy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class StudyPanelViewModelTest : MainDispatcherTest() {
    private val ayah = AyahKey(90, 1)
    private val word = WordRef(ayah, 2)
    private val player = FakeWordAudioPlayer()
    private val session = StudySession()
    private val downloaded = FakeDownloadedTafsirRepository()

    // 90:1 has four words, 90:2 three; 89:30 (the end of al-Fajr) two. Each ayah is on its own test page.
    private val words = testAyahWords(ayah, 4) + testAyahWords(AyahKey(90, 2), 3) + testAyahWords(AyahKey(89, 30), 2)
    private val mushaf =
        FakeMushafRepository(
            pages = mapOf(593 to listOf(AyahKey(89, 30)), 594 to listOf(ayah), 595 to listOf(AyahKey(90, 2))),
        )
    private val study =
        FakeStudyRepository(
            words = words,
            ayahs = mapOf(ayah to AyahStudy(ayah, "لَآ أُقۡسِمُ", irab = "irab", nozool = null, tajweedNotes = "t")),
            tafsirTexts = mapOf(ayah to mapOf(1 to "mukhtasar", 3 to "saadi")),
            surahs = mapOf(90 to testSurahStudy(90), 89 to testSurahStudy(89)),
            benefits = mapOf(594 to listOf("one", "two"), 595 to listOf("three")),
        )

    private fun viewModel(
        repository: FakeStudyRepository = study,
        start: StudyFocus = StudyFocus(word, page = 594),
        open: StudySegment = StudySegment.WORD,
    ) = StudyPanelViewModel(
        start,
        repository,
        downloaded,
        mushaf,
        player,
        session,
        logger,
        Dispatchers.Unconfined,
        open,
    )

    @Test
    fun opensOnTheWordWithEveryPartLoaded() =
        runTest {
            val state = viewModel().state.value

            assertEquals(StudySegment.WORD, state.segment)
            val wordPart = assertIs<Loadable.Ready<WordPart>>(state.word).value
            assertEquals(word, wordPart.study.ref)
            assertEquals(4, wordPart.ayahWords.size)
            assertEquals(WordTab.entries, wordPart.tabs)
            assertEquals(WordTab.MEANING, wordPart.selected)
            assertEquals(listOf("one", "two"), assertIs<Loadable.Ready<PagePart>>(state.page).value.benefits)
            assertEquals(90, assertIs<Loadable.Ready<SurahPart>>(state.surah).value.study.surah)
        }

    @Test
    fun theCardOfASurahOpensItsStudyThisTimeOnly() =
        runTest {
            val fromCard = viewModel(start = StudyFocus(WordRef(ayah, 1), page = 594), open = StudySegment.SURAH)
            assertEquals(StudySegment.SURAH, fromCard.state.value.segment)
            // Its arrows go from surah to surah at once.
            fromCard.goBack()
            assertEquals(AyahKey(89, 1), fromCard.state.value.focus.ayah)
            assertEquals(StudySegment.WORD, viewModel().state.value.segment)
        }

    @Test
    fun theAyahWaitsForItsWords() =
        runTest {
            // Its texts are there first; tabs shown for them alone would change once the words arrive.
            study.wordsGate = CompletableDeferred()
            val viewModel = viewModel()
            assertEquals(Loadable.Loading, viewModel.state.value.ayah)
            assertEquals(Loadable.Loading, viewModel.state.value.word)

            study.wordsGate?.complete(Unit)
            advanceUntilIdle()
            val ayahPart = assertIs<Loadable.Ready<AyahPart>>(viewModel.state.value.ayah).value
            assertTrue(AyahTab.MUKHTASAR in ayahPart.tabs && AyahTab.SARF in ayahPart.tabs)
        }

    @Test
    fun theAyahOffersOnlyTabsWithContent() =
        runTest {
            val ayahPart = assertIs<Loadable.Ready<AyahPart>>(viewModel().state.value.ayah).value

            // No nozool; every test word has i'rab, so both i'rab sources are offered. Test words have no reading
            // differences («qiraat» has no reader entries), so القراءات is hidden.
            assertEquals(
                listOf(AyahTab.MUKHTASAR, AyahTab.TAFSIR, AyahTab.TAJWEED, AyahTab.SARF, AyahTab.IRAB),
                ayahPart.tabs,
            )
            assertEquals("لَآ أُقۡسِمُ", ayahPart.text)
            // المختصر has its own tab; التفسير falls on the first other book with text, السعدي.
            assertEquals(3, ayahPart.tafsirBook?.id)
            assertEquals(listOf(IrabSource.WORDS, IrabSource.AYAH), ayahPart.content.irabSources)
        }

    @Test
    fun theTafsirTabHasTheDownloadedBooksWithTextForTheAyah() =
        runTest {
            // The phone's pack holds المختصر alone; every other book of the tab is a downloaded one.
            val phone = FakeStudyRepository(words = words, tafsirTexts = mapOf(ayah to mapOf(1 to "mukhtasar")))
            val installed = listOf("qurtubi", "saadi", "katheer", "nasafi")
            installed.forEach { downloaded.setState(it, TafsirDownloadState.Downloaded) }
            downloaded.setText("qurtubi", ayah, "qurtubi text")
            downloaded.setText("saadi", ayah, "saadi text")
            downloaded.setText("nasafi", ayah, "-")

            val viewModel = viewModel(phone)
            val first = assertIs<Loadable.Ready<AyahPart>>(viewModel.state.value.ayah).value
            assertTrue(AyahTab.TAFSIR in first.tabs)
            // In the order of the tafsir screen, which the catalog of downloads has the other way round. ابن كثير has
            // no entry for this ayah and النسفي an empty one.
            assertEquals(listOf("saadi", "qurtubi"), first.content.tafsirBooks.map { it.slug })
            assertEquals("saadi", first.tafsirBook?.slug)

            viewModel.selectTafsirBook(testBook("qurtubi").id)
            val chosen = assertIs<Loadable.Ready<AyahPart>>(viewModel.state.value.ayah).value
            assertEquals("qurtubi text", chosen.content.tafsirText(assertNotNull(chosen.tafsirBook).id))
        }

    @Test
    fun aFailedReadOfTheDownloadedBooksKeepsThePacksTexts() =
        runTest {
            downloaded.readFailure = IllegalStateException("broken")

            val part = assertIs<Loadable.Ready<AyahPart>>(viewModel().state.value.ayah).value

            assertEquals("mukhtasar", part.content.mukhtasar)
            assertEquals("saadi", part.tafsirBook?.slug)
        }

    @Test
    fun qiraatListsOnlyTheWordsWhoseReadersDiffer() =
        runTest {
            val differing = "لا خلاف\n---{عند الوصل}---\n@السوسي/قرأ بالإدغام.@باقي الرواة/بالإظهار."
            val repository =
                FakeStudyRepository(
                    words = words + (word to testWordStudy(word).copy(qiraat = differing)),
                    tafsirTexts = mapOf(ayah to mapOf(1 to "mukhtasar")),
                )

            val content = assertIs<Loadable.Ready<AyahPart>>(viewModel(repository).state.value.ayah).value.content

            assertEquals(listOf(word), content.qiraatWords.map { it.first.ref })
            assertTrue(AyahTab.QIRAAT in content.tabs)
        }

    @Test
    fun tabsCarryOverToTheNextPanelAndFallBackWhereMissing() =
        runTest {
            val first = viewModel()
            first.show(StudyPlace(StudySegment.SURAH))
            first.show(StudyPlace(StudySegment.WORD, WordTab.RASM))
            first.show(StudyPlace(StudySegment.SURAH, SurahTab.GOALS))

            val withoutRasm = FakeStudyRepository(words = words + (word to testWordStudy(word).copy(rasm = "-")))
            val second = viewModel(withoutRasm).state.value

            assertEquals(WordTab.MEANING, assertIs<Loadable.Ready<WordPart>>(second.word).value.selected)
            assertEquals(WordTab.RASM, session.panelChoices.value.wordTab)
            assertEquals(SurahTab.GOALS, session.panelChoices.value.surahTab)
        }

    @Test
    fun aSwipeGoesThroughTheTabsOfEverySegment() =
        runTest {
            val state =
                viewModel(
                    FakeStudyRepository(words = words, surahs = mapOf(90 to testSurahStudy(90))),
                ).state.value

            // After إحصائيات comes the first tab of الآية. This pack has no benefits of the page, which stays a place
            // of its own: without it a swipe could not get from الآية to السورة.
            val surahTabs = assertIs<Loadable.Ready<SurahPart>>(state.surah).value.tabs
            assertEquals(
                WordTab.entries.map { StudyPlace(StudySegment.WORD, it) } +
                    listOf(AyahTab.SARF, AyahTab.IRAB).map { StudyPlace(StudySegment.AYAH, it) } +
                    StudyPlace(StudySegment.PAGE) +
                    surahTabs.map { StudyPlace(StudySegment.SURAH, it) },
                state.places(),
            )
            assertEquals(state.places().size, state.places().distinctBy { it.key }.size)
        }

    @Test
    fun aSwipeIntoALoadingSegmentOpensItsNearEnd() =
        runTest {
            viewModel().show(StudyPlace(StudySegment.AYAH, AyahTab.TAJWEED))
            study.wordsGate = CompletableDeferred()
            val viewModel = viewModel()

            viewModel.arrive(StudyPlace(StudySegment.AYAH))
            study.wordsGate?.complete(Unit)
            advanceUntilIdle()

            // The first tab, not the remembered one; and it is the one to come back to once the pager is there.
            val first = StudyPlace(StudySegment.AYAH, AyahTab.MUKHTASAR)
            assertEquals(first, viewModel.state.value.placeIn(StudySegment.AYAH))
            viewModel.arrive(first)
            viewModel.show(StudyPlace(StudySegment.WORD))
            assertEquals(first, viewModel.state.value.placeIn(StudySegment.AYAH))
        }

    @Test
    fun aTabShownInPlaceOfAMissingOneDoesNotReplaceTheChoice() =
        runTest {
            viewModel().show(StudyPlace(StudySegment.WORD, WordTab.RASM))

            // The pager tells where it is, also when the reader did not move it.
            val withoutRasm = FakeStudyRepository(words = words + (word to testWordStudy(word).copy(rasm = "-")))
            val second = viewModel(withoutRasm)
            second.arrive(second.state.value.placeIn(StudySegment.WORD))
            assertEquals(WordTab.RASM, session.panelChoices.value.wordTab)

            second.arrive(StudyPlace(StudySegment.WORD, WordTab.IRAB))
            assertEquals(WordTab.IRAB, session.panelChoices.value.wordTab)
        }

    @Test
    fun everyPanelOpensOnTheWordWhicheverSegmentTheLastOneShowed() =
        runTest {
            val first = viewModel()
            first.show(StudyPlace(StudySegment.SURAH))
            assertEquals(StudySegment.SURAH, first.state.value.segment)

            assertEquals(StudySegment.WORD, viewModel().state.value.segment)
        }

    @Test
    fun theAyahShowsItsWordsEvenWithoutAyahTexts() =
        runTest {
            val ayahPart = viewModel(FakeStudyRepository(words = words)).state.value.ayah

            assertEquals(
                listOf(AyahTab.SARF, AyahTab.IRAB),
                assertIs<Loadable.Ready<AyahPart>>(ayahPart).value.tabs,
            )
        }

    @Test
    fun aWordMissingFromThePackIsUnavailable() =
        runTest {
            val state = viewModel(start = StudyFocus(WordRef(ayah, 9), page = 594)).state.value

            assertEquals(Loadable.Unavailable, state.word)
            assertIs<Loadable.Ready<AyahPart>>(state.ayah)
        }

    @Test
    fun anUnreadablePackLeavesEveryPartUnavailable() =
        runTest {
            val state = viewModel(FakeStudyRepository(failure = IllegalStateException("broken"))).state.value

            assertEquals(Loadable.Unavailable, state.word)
            assertEquals(Loadable.Unavailable, state.ayah)
            assertEquals(Loadable.Unavailable, state.page)
            assertEquals(Loadable.Unavailable, state.surah)
        }

    @Test
    fun theWordArrowsStepThroughTheAyahAndIntoTheNext() =
        runTest {
            val viewModel = viewModel(start = StudyFocus(WordRef(ayah, 3), page = 594))

            viewModel.goForward()
            assertEquals(WordRef(ayah, 4), viewModel.state.value.focus.word)

            viewModel.goForward()
            val state = viewModel.state.value
            assertEquals(WordRef(AyahKey(90, 2), 1), state.focus.word)
            // The page follows the ayah, and its benefits are read again.
            assertEquals(595, state.focus.page)
            assertEquals(listOf("three"), assertIs<Loadable.Ready<PagePart>>(state.page).value.benefits)
        }

    @Test
    fun steppingBackFromAFirstWordLandsOnTheLastWordOfThePreviousSurah() =
        runTest {
            val viewModel = viewModel(start = StudyFocus(WordRef(ayah, 1), page = 594))

            viewModel.goBack()

            val state = viewModel.state.value
            assertEquals(WordRef(AyahKey(89, 30), 2), state.focus.word)
            assertEquals(593, state.focus.page)
            assertEquals(89, assertIs<Loadable.Ready<SurahPart>>(state.surah).value.study.surah)
        }

    @Test
    fun aStepStillReadingWhereItGoesIsDroppedWhenTheActionsOpen() =
        runTest {
            // «السابق» on a first word reads the previous ayah's words first; «خيارات الآية» tapped meanwhile opens
            // the actions of the ayah on screen, and they must not move to another ayah under the reader.
            val viewModel = viewModel(start = StudyFocus(WordRef(ayah, 1), page = 594))
            study.wordsGate = CompletableDeferred()

            viewModel.goBack()
            viewModel.leavePanel()
            study.wordsGate?.complete(Unit)
            advanceUntilIdle()

            assertEquals(WordRef(ayah, 1), viewModel.state.value.focus.word)
        }

    @Test
    fun theArrowsOfEachSegmentMoveByItsUnit() =
        runTest {
            val viewModel = viewModel()

            viewModel.show(StudyPlace(StudySegment.AYAH))
            viewModel.goForward()
            assertEquals(WordRef(AyahKey(90, 2), 1), viewModel.state.value.focus.word)

            viewModel.show(StudyPlace(StudySegment.PAGE))
            viewModel.goBack()
            assertEquals(594, viewModel.state.value.focus.page)
            assertEquals(AyahKey(90, 2), viewModel.state.value.focus.ayah)

            viewModel.show(StudyPlace(StudySegment.SURAH))
            viewModel.goBack()
            assertEquals(WordRef(AyahKey(89, 1), 1), viewModel.state.value.focus.word)
        }

    @Test
    fun theArrowsStopAtTheEndsOfTheMushaf() =
        runTest {
            val last = viewModel(start = StudyFocus(word, page = 604))
            last.show(StudyPlace(StudySegment.PAGE))

            assertFalse(last.state.value.canGoForward)
            assertTrue(last.state.value.canGoBack)
            last.goForward()
            assertEquals(604, last.state.value.focus.page)

            val first = viewModel(start = StudyFocus(WordRef(AyahKey(1, 1), 1), page = 1))
            first.show(StudyPlace(StudySegment.SURAH))
            assertFalse(first.state.value.canGoBack)
        }

    @Test
    fun playbackStreamsTheWordAndStopsWhenTheWordChanges() =
        runTest {
            val viewModel = viewModel()

            viewModel.togglePlayback()
            player.state.value = PlaybackState.PLAYING
            viewModel.goForward()

            val url = "https://resources.surahpedia.com/Word_by-Word/90/090001002.mp3"
            assertEquals(listOf(url, url), player.toggled)
        }

    @Test
    fun closingThePanelReleasesThePlayer() =
        runTest {
            val store = ViewModelStore()
            ViewModelProvider
                .create(store, viewModelFactory { initializer { viewModel() } })[StudyPanelViewModel::class]

            store.clear()

            assertTrue(player.released)
        }
}
