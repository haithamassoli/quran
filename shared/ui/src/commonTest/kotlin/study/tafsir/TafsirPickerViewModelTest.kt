package com.haithamassoli.aywabayan.ui.study.tafsir

import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.ui.testing.FakeDownloadedTafsirRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import com.haithamassoli.aywabayan.ui.testing.FakeStudyRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import com.haithamassoli.aywabayan.ui.testing.TestTafsirBooks
import com.haithamassoli.aywabayan.ui.testing.testBook
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class TafsirPickerViewModelTest : MainDispatcherTest() {
    private val settings = FakeSettingsRepository()
    private val downloaded = FakeDownloadedTafsirRepository()

    private fun viewModel() =
        TafsirPickerViewModel(TafsirChoiceReader(FakeStudyRepository(), downloaded, settings, logger))

    private fun TafsirPickerViewModel.selectedIds() = assertNotNull(state.value).selected.map { it.id }

    private fun TafsirPickerViewModel.otherIds() = assertNotNull(state.value).others.map { it.id }

    @Test
    fun formerBundledChoicesReturnInSavedOrderAfterDownload() =
        runTest {
            val saved = listOf("tabary", "katheer", "baghawy", "saadi", "moyassar")
            settings.tafsirSelectionState.value = saved
            val study = FakeStudyRepository(books = TestTafsirBooks.take(1))
            val picker = TafsirPickerViewModel(TafsirChoiceReader(study, downloaded, settings, logger))

            assertEquals(emptyList(), picker.selectedIds())
            assertEquals(saved, settings.tafsirSelectionState.value)
            saved.reversed().forEach { downloaded.setState(it, TafsirDownloadState.Downloaded) }
            assertEquals(saved, picker.selectedIds())
        }

    @Test
    fun startsWithAlMukhtasarAndOffersTheOtherBooksAndTheAyahSections() =
        runTest {
            val viewModel = viewModel()

            assertEquals(listOf("mokhtasar"), viewModel.selectedIds())
            assertEquals(listOf("moyassar", "saadi", "@irab", "@nozool"), viewModel.otherIds())
            assertNull(settings.tafsirSelectionState.value)
        }

    @Test
    fun theBooksOnTheDeviceAreOfferedInTheOrderOfTheirCategories() =
        runTest {
            // The catalog lists الجلالين first, and الكشاف and أيسر التفاسير after it in that order.
            listOf("jalalayn", "asbab-nuzul-wahidi", "kashshaf", "aysar-jazairi").forEach {
                downloaded.setState(it, TafsirDownloadState.Downloaded)
            }
            downloaded.setState("qurtubi", TafsirDownloadState.Damaged)

            val sources = assertNotNull(viewModel().state.value).available

            assertEquals(
                listOf(
                    listOf("mokhtasar", "moyassar", "saadi", "aysar-jazairi"),
                    listOf("jalalayn", "kashshaf", "@irab", "asbab-nuzul-wahidi", "@nozool"),
                ).flatten(),
                sources.map { it.id },
            )
            assertEquals(TafsirSource.Book(testBook("jalalayn")), sources[4])
        }

    @Test
    fun tickingAddsAtTheEndAndUntickingRemovesAndBothAreSaved() =
        runTest {
            val viewModel = viewModel()

            viewModel.toggle("@irab")
            viewModel.toggle("saadi")
            assertEquals(listOf("mokhtasar", "@irab", "saadi"), viewModel.selectedIds())
            assertEquals(listOf("mokhtasar", "@irab", "saadi"), settings.tafsirSelectionState.value)

            viewModel.toggle("mokhtasar")
            assertEquals(listOf("@irab", "saadi"), viewModel.selectedIds())
            assertEquals(listOf("moyassar", "mokhtasar", "@nozool").sorted(), viewModel.otherIds().sorted())
            assertEquals(listOf("@irab", "saadi"), settings.tafsirSelectionState.value)
        }

    @Test
    fun theTafsirModeShowsTheChosenTafsirsInTheirOrder() {
        val choices = tafsirChoices(TestTafsirBooks, emptyList(), stored = listOf("saadi", "mokhtasar"))

        assertEquals(TafsirModeChoice(choices.selected), choices.shown)
        assertEquals(listOf("saadi", "mokhtasar"), choices.shown.sources.map { it.id })
    }

    @Test
    fun theOrderADragLeavesIsShownAndSaved() =
        runTest {
            settings.tafsirSelectionState.value = listOf("mokhtasar", "moyassar", "saadi")
            val viewModel = viewModel()

            viewModel.reorder(listOf("saadi", "mokhtasar", "moyassar"))

            assertEquals(listOf("saadi", "mokhtasar", "moyassar"), viewModel.selectedIds())
            assertEquals(listOf("saadi", "mokhtasar", "moyassar"), settings.tafsirSelectionState.value)
        }

    @Test
    fun anOrderThatIsNotOfTheChosenTafsirsIsIgnored() =
        runTest {
            settings.tafsirSelectionState.value = listOf("mokhtasar", "moyassar")
            val viewModel = viewModel()

            viewModel.reorder(listOf("moyassar", "saadi"))
            viewModel.reorder(listOf("moyassar"))
            viewModel.reorder(listOf("moyassar", "mokhtasar", "@irab"))

            assertEquals(listOf("mokhtasar", "moyassar"), viewModel.selectedIds())
            assertEquals(listOf("mokhtasar", "moyassar"), settings.tafsirSelectionState.value)
        }

    @Test
    fun theAccessibilityActionsMoveByOnePlaceAndSave() =
        runTest {
            settings.tafsirSelectionState.value = listOf("mokhtasar", "moyassar", "saadi")
            val viewModel = viewModel()

            viewModel.moveBy("mokhtasar", 1)
            assertEquals(listOf("moyassar", "mokhtasar", "saadi"), settings.tafsirSelectionState.value)
            viewModel.moveBy("moyassar", -1)
            viewModel.moveBy("saadi", 1)
            assertEquals(listOf("moyassar", "mokhtasar", "saadi"), viewModel.selectedIds())
        }

    @Test
    fun aDeletedBookKeepsItsPlaceForWhenItComesBack() =
        runTest {
            settings.tafsirSelectionState.value = listOf("jalalayn", "mokhtasar", "saadi")
            val viewModel = viewModel()
            assertEquals(listOf("mokhtasar", "saadi"), viewModel.selectedIds())

            viewModel.reorder(listOf("saadi", "mokhtasar"))
            assertEquals(listOf("jalalayn", "saadi", "mokhtasar"), settings.tafsirSelectionState.value)

            downloaded.setState("jalalayn", TafsirDownloadState.Downloaded)
            assertEquals(listOf("jalalayn", "saadi", "mokhtasar"), viewModel.selectedIds())
        }

    @Test
    fun reorderedKeepsTheIdsThatAreNotShownInTheirPlaces() {
        val ids = listOf("a", "hidden", "b", "c")

        assertEquals(listOf("c", "hidden", "a", "b"), ids.reordered(listOf("c", "a", "b")))
        assertEquals(listOf("b", "hidden", "a", "c"), ids.reordered(listOf("b", "a")))
        assertEquals(ids, ids.reordered(listOf("a", "missing")))
        assertEquals(ids, ids.reordered(listOf("a", "a")))
    }

    @Test
    fun withoutBundledBooksNothingIsChosenByDefault() {
        val choices = tafsirChoices(bundled = emptyList(), installed = emptyList(), stored = null)

        assertEquals(emptyList(), choices.selected)
        assertEquals(listOf(TafsirSource.Irab, TafsirSource.Nozool), choices.others)
    }

    @Test
    fun aStoredSelectionReplacesTheDefault() {
        val choices = tafsirChoices(TestTafsirBooks, emptyList(), stored = listOf("saadi", "@nozool"))

        assertEquals(listOf(TafsirSource.Book(TestTafsirBooks[2]), TafsirSource.Nozool), choices.selected)
    }
}
