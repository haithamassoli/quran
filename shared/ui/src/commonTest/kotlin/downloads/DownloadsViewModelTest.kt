package com.haithamassoli.aywabayan.ui.downloads

import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.TOTAL_AYAHS
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.data.listening.ListeningLibrary
import com.haithamassoli.aywabayan.data.listening.SurahProgress
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.listening.TestLibrary
import com.haithamassoli.aywabayan.ui.listening.TestPlayer
import com.haithamassoli.aywabayan.ui.testing.FakeDownloadedTafsirRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
internal class DownloadsViewModelTest : MainDispatcherTest() {
    private val reciter = Reciters.all.first()
    private val books = FakeDownloadedTafsirRepository()

    @Test
    fun theSizeFollowsTheDiskOnceADownloadRestsAndDropsToNothingWhenItIsRemoved() =
        runTest {
            val library = DiskLibrary()
            val viewModel = viewModel(library)

            fun shown() = viewModel.reciters.value.first { it.reciter == reciter }

            viewModel.download(reciter)
            runCurrent()
            library.finish(1)
            runCurrent()
            library.progress(100)
            runCurrent()
            // While it runs, the size grows with the ayahs: no walk over the files for every one of them.
            assertEquals(reciter.downloadBytes * (7 + 100) / TOTAL_AYAHS, shown().bytes)
            assertEquals(0, library.measured)

            library.onDisk = 123_456_789
            library.finish(114)
            runCurrent()
            assertEquals(123_456_789, shown().bytes, "a finished download shows what its files take")
            assertEquals(1, library.measured)

            viewModel.remove(reciter)
            runCurrent()
            assertEquals(0, shown().bytes, "a removed reciter still counted in the space used")
            assertEquals(false, shown().onDevice)

            // Downloaded again to the same count: measured again, not the figure of the removed files.
            viewModel.download(reciter)
            runCurrent()
            library.onDisk = 987_654_321
            library.finish(114)
            runCurrent()
            assertEquals(987_654_321, shown().bytes)
        }

    @Test
    fun aTafsirIsWeighedWhenItArrivesOnTheDeviceAndForgottenWhenItLeaves() =
        runTest {
            val viewModel = viewModel(DiskLibrary())
            val book = DownloadableTafsirs.all.first()
            runCurrent()
            assertEquals(emptyMap(), viewModel.tafsirBytes.value)

            books.download(book.slug)
            runCurrent()
            assertEquals(mapOf(book.slug to book.sizeBytes), viewModel.tafsirBytes.value)

            // Downloaded again after damage: its copy stays on the disk until the new one replaces it.
            books.setState(book.slug, TafsirDownloadState.Damaged)
            books.setState(book.slug, TafsirDownloadState.Downloading(0.3f))
            runCurrent()
            assertEquals(mapOf(book.slug to book.sizeBytes), viewModel.tafsirBytes.value)

            // The new download failed and the book was deleted.
            books.setState(book.slug, TafsirDownloadState.NotDownloaded)
            runCurrent()
            assertEquals(emptyMap(), viewModel.tafsirBytes.value, "a deleted book still counted in the space used")

            // A first download has no file to weigh until it is installed.
            books.setState(book.slug, TafsirDownloadState.Queued)
            runCurrent()
            assertEquals(emptyMap(), viewModel.tafsirBytes.value)
        }

    private fun TestScope.viewModel(library: ListeningLibrary): DownloadsViewModel {
        val controller = ListeningController(library, backgroundScope, createPlayer = { TestPlayer() }) { it }
        return DownloadsViewModel(controller, library, books, TajweedDownload(TestTajweedFiles(), backgroundScope))
    }
}

/** A download the test moves along by hand, and a disk whose size it sets. */
private class DiskLibrary : ListeningLibrary by TestLibrary() {
    var onDisk = 0L
    var measured = 0
        private set
    private var report: (suspend (SurahProgress) -> Unit)? = null
    private val last = MutableStateFlow(0)

    /** The surah under way has [ayahs] on the device. */
    suspend fun progress(ayahs: Int) = report!!(SurahProgress(ayahs, 0.5f))

    /** Lets every surah up to [surah] finish. */
    fun finish(surah: Int) {
        last.value = surah
    }

    override suspend fun download(
        reciter: String,
        surah: Int,
        progress: suspend (SurahProgress) -> Unit,
    ) {
        report = progress
        last.first { it >= surah }
        progress(SurahProgress(Surahs.all[surah - 1].ayahCount, 1f))
    }

    override suspend fun bytes(reciter: String): Long {
        measured++
        return onDisk
    }

    override suspend fun remove(reciter: String) {
        onDisk = 0
        last.value = 0
    }
}
