package com.haithamassoli.aywabayan.ui.study.tafsir

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.PageAyah
import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.data.settings.PageMode
import com.haithamassoli.aywabayan.data.study.PrintedAyah
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.study.StudyCardPart
import com.haithamassoli.aywabayan.ui.study.StudyChunk
import com.haithamassoli.aywabayan.ui.study.StudySpan
import com.haithamassoli.aywabayan.ui.study.StudySpanKind
import com.haithamassoli.aywabayan.ui.testing.FakeDownloadedTafsirRepository
import com.haithamassoli.aywabayan.ui.testing.FakeReaderMushafRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import com.haithamassoli.aywabayan.ui.testing.FakeStudyRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import com.haithamassoli.aywabayan.ui.testing.TestTafsirBooks
import com.haithamassoli.aywabayan.ui.testing.page10Line3
import com.haithamassoli.aywabayan.ui.testing.testBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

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

    private fun viewModel(
        mushaf: MushafRepository = this.mushaf,
        study: StudyRepository = this.study,
    ) = TafsirReadingViewModel(
        mushaf = mushaf,
        studyRepository = study,
        downloadedTafsirRepository = downloaded,
        choiceReader = TafsirChoiceReader(study, downloaded, settings, logger),
        textSettings = settings,
        logger = logger,
        loadDispatcher = Dispatchers.Unconfined,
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
    fun onlyTheChosenBundledBooksAreRead() =
        runTest {
            viewModel().loadPage(10, listOf(saadi, TafsirSource.Irab, mokhtasar))

            assertEquals(listOf(setOf(saadi.book.id, mokhtasar.book.id)), study.tafsirBooksAsked)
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
    fun eachModeKeepsItsOwnTextSizeAndTip() =
        runTest {
            val viewModel = viewModel()
            assertEquals(1f, viewModel.textScale(quranText = true).value)
            assertEquals(1f, viewModel.textScale(quranText = false).value)

            viewModel.saveTextScale(quranText = true, scale = 1.6f)
            viewModel.tipSeen(PageMode.TEXT)

            assertEquals(1.6f, viewModel.textScale(quranText = true).value)
            assertEquals(1f, viewModel.textScale(quranText = false).value)
            assertEquals(setOf(PageMode.TEXT), viewModel.tipsSeen.value)
        }

    @Test
    fun theTextMushafReadsTheTextsAloneWithoutTheStudyOfEachAyah() =
        runTest {
            val page = assertNotNull(viewModel().loadPage(10, emptyList()))

            assertEquals(listOf(TafsirPageAyah(ayah, "إِنَّ ٱلَّذِينَ", emptyList())), page.ayahs)
            assertEquals(0, study.ayahReads)
        }

    @Test
    fun everyCardIsHeadedByItsSourceWithTheTextsToCopyAndAnAyahWithoutOneSaysSo() {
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

        val m = StudyCardPart.Text(StudyChunk(listOf(StudySpan("m", StudySpanKind.PLAIN))), index = 0)
        assertEquals(
            listOf(
                TafsirRow.Ayah(page.ayahs[0]),
                TafsirRow.TafsirName(AyahKey(2, 286), mokhtasar, text = "m", ayahText = "text"),
                TafsirRow.TafsirPart(AyahKey(2, 286), mokhtasar, m, last = true),
                TafsirRow.SurahTitle(3),
                TafsirRow.Ayah(page.ayahs[1]),
                TafsirRow.NoText(first),
            ),
            tafsirRows(page, listOf(mokhtasar)),
        )
        assertEquals(
            tafsirRows(page, listOf(mokhtasar)).subList(1, 3),
            tafsirRows(page, listOf(mokhtasar, saadi)).subList(1, 3),
        )
        assertEquals(TafsirRow.NoneChosen, tafsirRows(page, emptyList()).first())
    }

    @Test
    fun aLongTafsirIsCutIntoPartsWithOneCardAroundThem() {
        val ayah = AyahKey(2, 196)
        val long = List(4) { "فقرة رقم $it ".repeat(60).trim() }.joinToString("\n") + " ¬حاشية¥"
        val page =
            TafsirPage(number = 30, ayahs = listOf(TafsirPageAyah(ayah, "text", listOf(TafsirText(saadi, long)))))

        val rows = tafsirRows(page, listOf(saadi))
        val parts = rows.filterIsInstance<TafsirRow.TafsirPart>()

        // One header for the card, however many parts its text is cut into; it opens the card.
        assertEquals(1, rows.count { it is TafsirRow.TafsirName })
        assertTrue(parts.size > 2, "parts: ${parts.size}")
        assertEquals(List(parts.size - 1) { false } + true, parts.map { it.last })
        assertIs<StudyCardPart.Footnote>(parts.last().part)
        assertEquals(parts.size, parts.map { it.key }.toSet().size)
    }

    @Test
    fun aFoundAyahIsTheIndexOfItsRowAfterTheLongTafsirsBeforeIt() {
        val long = List(4) { "فقرة رقم $it ".repeat(60).trim() }.joinToString("\n")
        val next = AyahKey(2, 197)
        val page =
            TafsirPage(
                number = 30,
                ayahs =
                    listOf(
                        TafsirPageAyah(AyahKey(2, 196), "text", listOf(TafsirText(saadi, long))),
                        TafsirPageAyah(next, "text", emptyList()),
                    ),
            )

        val rows = tafsirRows(page, listOf(saadi))
        val index = rows.indexOfFirst { it is TafsirRow.Ayah && it.ayah.key == next }

        // The first ayah, its card's header, then one row per chunk of its tafsir.
        assertEquals(2 + TafsirText(saadi, long).document.chunks.size, index)
    }

    @Test
    fun theBasmalaStandsAboveEverySurahButAlFatihahAndAtTawbah() {
        val surahs = listOf(1, 2, 9, 114)
        val page = TafsirPage(1, surahs.map { TafsirPageAyah(AyahKey(it, 1), "text", emptyList()) }, basmala = "b")

        val rows = tafsirRows(page, emptyList(), quranTextOnly = true)

        assertEquals(
            listOf(TafsirRow.Basmala(2, "b"), TafsirRow.Basmala(114, "b")),
            rows.filter { it is TafsirRow.Basmala },
        )
        // Between the surah's name and its first ayah.
        val opening = rows.indexOf(TafsirRow.Basmala(2, "b"))
        assertEquals(TafsirRow.SurahTitle(2), rows[opening - 1])
        assertEquals(TafsirRow.Ayah(page.ayahs[1]), rows[opening + 1])
    }

    @Test
    fun aPageReadsTheBasmalaOnlyWhereASurahThatHasItStarts() =
        runTest {
            val texts =
                listOf(AyahKey(1, 1) to "بِسۡمِ ٱللَّهِ", AyahKey(2, 1) to "الٓمٓ", AyahKey(9, 1) to "بَرَآءَةٞ")
                    .associate { (key, text) ->
                        key to
                            AyahStudy(key, text, irab = null, nozool = null, tajweedNotes = null)
                    }
            // Each of these ayahs is alone on the page of its surah's number.
            val openings =
                object : MushafRepository by mushaf {
                    override suspend fun page(number: Int): MushafPage {
                        val first = AyahKey(number, 1)
                        val page = page10Line3(number)
                        return page.copy(
                            ayahs = listOf(PageAyah(first, section = 1, segments = emptyList())),
                            markers = page.markers.map { it.copy(ayah = first) },
                        )
                    }
                }
            val viewModel = viewModel(openings, FakeStudyRepository(ayahs = texts))

            assertEquals("بِسۡمِ ٱللَّهِ", assertNotNull(viewModel.loadPage(2, emptyList())).basmala)
            assertNull(assertNotNull(viewModel.loadPage(9, emptyList())).basmala)
        }

    @Test
    fun theQuranTextAloneIsTheAyahsWithoutAPromptToChoose() {
        val page = TafsirPage(number = 50, ayahs = listOf(TafsirPageAyah(AyahKey(3, 1), "الٓمٓ", emptyList())))

        assertEquals(
            listOf(TafsirRow.SurahTitle(3), TafsirRow.Ayah(page.ayahs[0])),
            tafsirRows(page, emptyList(), quranTextOnly = true),
        )
    }

    @Test
    fun theWholeTextIsReadOnceAndAFailureIsTriedAgain() =
        runTest {
            val viewModel = viewModel()
            study.failure = IllegalStateException("broken pack")
            assertNull(viewModel.loadColumn())
            study.failure = null
            study.printed = listOf(PrintedAyah(ayah, 10, "إِنَّ ٱلَّذِينَ"))
            val rows = assertNotNull(viewModel.loadColumn())
            assertEquals(rows, viewModel.loadColumn())
            assertEquals(rows, viewModel.columnRows)
            assertEquals(1, study.quranTextReads)
        }
}
