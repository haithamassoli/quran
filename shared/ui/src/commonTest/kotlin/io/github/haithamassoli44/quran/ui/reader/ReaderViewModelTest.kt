package io.github.haithamassoli44.quran.ui.reader

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.data.pack.DataPackState
import io.github.haithamassoli44.quran.ui.testing.FakeDataPack
import io.github.haithamassoli44.quran.ui.testing.FakeReaderMushafRepository
import io.github.haithamassoli44.quran.ui.testing.FakeSettingsRepository
import io.github.haithamassoli44.quran.ui.testing.MainDispatcherTest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
internal class ReaderViewModelTest : MainDispatcherTest() {
    private val pack = FakeDataPack()
    private val mushaf = FakeReaderMushafRepository()
    private val settings = FakeSettingsRepository()

    private fun viewModel(
        initialPage: Int? = null,
        pack: FakeDataPack = this.pack,
    ) = ReaderViewModel(initialPage, pack, mushaf, settings, logger)

    @Test
    fun installsThePackOnCreation() =
        runTest {
            val viewModel = viewModel()
            assertEquals(1, pack.installCalls)
            assertEquals(DataPackState.Ready, viewModel.packState.value)
        }

    @Test
    fun retryInstallsAgain() =
        runTest {
            val pack = FakeDataPack(listOf(DataPackState.Failed("disk full")))
            val viewModel = viewModel(pack = pack)
            viewModel.retryInstall()
            assertEquals(2, pack.installCalls)
        }

    @Test
    fun opensTheRequestedPage() =
        runTest {
            settings.lastPageState.value = 77
            assertEquals(50, viewModel(initialPage = 50).startPage.value)
        }

    @Test
    fun opensTheLastReadPageWithoutARequest() =
        runTest {
            settings.lastPageState.value = 77
            assertEquals(77, viewModel().startPage.value)
        }

    @Test
    fun opensPageOneOnFirstLaunchOrForInvalidPages() =
        runTest {
            assertEquals(1, viewModel().startPage.value)
            assertEquals(1, viewModel(initialPage = 605).startPage.value)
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
            val pack = FakeDataPack(listOf(DataPackState.Installing(0.5f)))
            val viewModel = viewModel(pack = pack)
            pack.state.value = DataPackState.Installing(0.6f)
            advanceTimeBy(ReaderViewModel.BARS_AUTO_HIDE_DELAY * 3)
            assertTrue(viewModel.barsVisible.value, "the bars wait for the pages")

            pack.state.value = DataPackState.Ready
            runCurrent()
            advanceTimeBy(ReaderViewModel.BARS_AUTO_HIDE_DELAY)
            runCurrent()
            assertFalse(viewModel.barsVisible.value)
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
            assertTrue(viewModel.topicSections.value)
            settings.topicSectionsState.value = false
            assertFalse(viewModel.topicSections.value)
        }

    @Test
    fun loadsAPageWithTheSurahNamesOfItsHeader() =
        runTest {
            mushaf.headerSurahs[604] = listOf(112, 113)
            val page = viewModel().loadPage(604)
            assertEquals(604, page?.page?.number)
            assertEquals("الإخلاص الفلق", page?.surahNames)
        }

    @Test
    fun aBrokenPageLoadsAsNull() =
        runTest {
            mushaf.failingPages += 9
            assertNull(viewModel().loadPage(9))
        }
}
