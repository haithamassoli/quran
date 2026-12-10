package com.haithamassoli.aywabayan.ui.study.tafsir

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.ui.testing.FakeDownloadedTafsirRepository
import com.haithamassoli.aywabayan.ui.testing.FakeReaderMushafRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import com.haithamassoli.aywabayan.ui.testing.FakeStudyRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import com.haithamassoli.aywabayan.ui.testing.TestTafsirBooks
import com.haithamassoli.aywabayan.ui.testing.page10Line3
import com.haithamassoli.aywabayan.ui.testing.testBook
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class TafsirReadingViewModelTest : MainDispatcherTest() {
    // Page 10 as the fake mushaf has it: 2:62 ends on the page, 2:63 starts on it and goes on to the next one.
    private val ayah = AyahKey(2, 62)
    private val mushaf = FakeReaderMushafRepository()
    private val study =
        FakeStudyRepository(
            ayahs =
                mapOf(
                    ayah to AyahStudy(ayah, "إِنَّ ٱلَّذِينَ", irab = "irab text", nozool = " ", tajweedNotes = null),
                ),
            tafsirTexts = mapOf(ayah to mapOf(1 to "mokhtasar text", 3 to "saadi text")),
        )
    private val downloaded = FakeDownloadedTafsirRepository()
    private val settings = FakeSettingsRepository()

    private fun viewModel() =
        TafsirReadingViewModel(
            mushaf = mushaf,
            studyRepository = study,
            downloadedTafsirRepository = downloaded,
            choiceReader = TafsirChoiceReader(study, downloaded, settings, logger),
            logger = logger,
        )

    private val mokhtasar = TafsirSource.Book(TestTafsirBooks[0])
    private val moyassar = TafsirSource.Book(TestTafsirBooks[1])
    private val saadi = TafsirSource.Book(TestTafsirBooks[2])

    @Test
    fun anAyahIsShownOnThePageWhereItEnds() {
        assertEquals(listOf(ayah), tafsirPageAyahs(page10Line3()))
    }

    @Test
    fun thePageShowsTheChosenTafsirsInTheReadersOrderAndSkipsTheEmptyOnes() =
        runTest {
            val page = assertNotNull(viewModel().loadPage(10, listOf(saadi, TafsirSource.Nozool, moyassar, mokhtasar)))

            val only = page.ayahs.single()
            assertEquals(ayah, only.key)
            assertEquals("إِنَّ ٱلَّذِينَ", only.text)
            assertEquals(
                listOf(TafsirText(saadi, "saadi text"), TafsirText(mokhtasar, "mokhtasar text")),
                only.tafsirs,
            )
        }

    @Test
    fun onlyTheChosenDownloadedBooksAreRead() =
        runTest {
            downloaded.setState("jalalayn", TafsirDownloadState.Downloaded)
            downloaded.setState("nasafi", TafsirDownloadState.Downloaded)
            downloaded.setText("jalalayn", ayah, "jalalayn text")
            downloaded.setText("nasafi", ayah, "nasafi text")
            val jalalayn = TafsirSource.Book(testBook("jalalayn"))

            val page = assertNotNull(viewModel().loadPage(10, listOf(TafsirSource.Irab, jalalayn)))

            assertEquals(
                listOf(TafsirText(TafsirSource.Irab, "irab text"), TafsirText(jalalayn, "jalalayn text")),
                page.ayahs.single().tafsirs,
            )
        }

    @Test
    fun noDownloadedBookIsReadWhenNoneIsChosen() =
        runTest {
            viewModel().loadPage(10, listOf(mokhtasar))

            assertEquals(0, downloaded.downloadedTafsirsCalls)
        }

    @Test
    fun aPageThatCannotBeReadIsNull() =
        runTest {
            mushaf.failingPages += 10

            assertNull(viewModel().loadPage(10, listOf(mokhtasar)))
        }

    @Test
    fun aBrokenStudyPackLeavesTheAyahWithoutTexts() =
        runTest {
            study.failure = IllegalStateException("broken pack")

            val only = assertNotNull(viewModel().loadPage(10, listOf(mokhtasar))).ayahs.single()

            assertEquals(TafsirPageAyah(ayah, text = null, tafsirs = emptyList()), only)
        }

    @Test
    fun theSelectionFollowsTheSettings() =
        runTest {
            val viewModel = viewModel()
            assertEquals(TafsirModeChoice(listOf(mokhtasar)), viewModel.selection.value)

            settings.tafsirSelectionState.value = listOf("@irab", "saadi")

            assertEquals(TafsirModeChoice(listOf(TafsirSource.Irab, saadi)), viewModel.selection.value)
        }

    @Test
    fun theQuranTextAloneHidesTheChosenTafsirsUntilTurnedOff() =
        runTest {
            val viewModel = viewModel()
            settings.tafsirSelectionState.value = listOf("@irab", "saadi")

            settings.quranTextOnlyState.value = true
            assertEquals(TafsirModeChoice(emptyList(), quranTextOnly = true), viewModel.selection.value)

            settings.quranTextOnlyState.value = false
            assertEquals(TafsirModeChoice(listOf(TafsirSource.Irab, saadi)), viewModel.selection.value)
        }

    @Test
    fun theRowsNameTheSourcesOnlyWhenSeveralAreChosenAndSayWhenAnAyahHasNone() {
        val first = AyahKey(3, 1)
        val page =
            TafsirPage(
                number = 50,
                ayahs =
                    listOf(
                        TafsirPageAyah(AyahKey(2, 286), "text", listOf(TafsirText(mokhtasar, "m"))),
                        TafsirPageAyah(first, "الٓمٓ", emptyList()),
                    ),
            )

        assertEquals(
            listOf(
                TafsirRow.Ayah(page.ayahs[0]),
                TafsirRow.Tafsir(AyahKey(2, 286), TafsirText(mokhtasar, "m"), named = false),
                TafsirRow.SurahTitle(3),
                TafsirRow.Ayah(page.ayahs[1]),
                TafsirRow.NoText(first),
            ),
            tafsirRows(page, listOf(mokhtasar)),
        )
        assertEquals(true, (tafsirRows(page, listOf(mokhtasar, saadi))[1] as TafsirRow.Tafsir).named)
        assertEquals(TafsirRow.NoneChosen, tafsirRows(page, emptyList()).first())
    }

    @Test
    fun theQuranTextAloneIsTheAyahsWithoutAPromptToChoose() {
        val page = TafsirPage(number = 50, ayahs = listOf(TafsirPageAyah(AyahKey(3, 1), "الٓمٓ", emptyList())))

        assertEquals(
            listOf(TafsirRow.SurahTitle(3), TafsirRow.Ayah(page.ayahs[0])),
            tafsirRows(page, emptyList(), quranTextOnly = true),
        )
    }
}
