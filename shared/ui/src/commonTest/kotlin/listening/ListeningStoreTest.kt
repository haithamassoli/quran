package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.data.listening.ListeningLibrary
import com.haithamassoli.aywabayan.data.listening.SurahProgress
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class ListeningStoreTest : MainDispatcherTest() {
    private val library = SlowToStopLibrary(TestLibrary())
    private val reciter = Reciters.all.first()
    private val state = MutableStateFlow(ListeningState())

    private fun TestScope.store(disk: ListeningLibrary = library) = ListeningStore(disk, backgroundScope, state)

    private fun shown() = state.value.downloads.getValue(reciter)

    @Test
    fun aDownloadResumedRightAfterACancelWaitsForTheCancelledWriter() =
        runTest {
            val store = store()
            store.download(reciter)
            runCurrent()
            store.cancel(reciter)
            store.download(reciter)
            runCurrent()
            assertEquals(1, library.writers, "the new download started beside the cancelled one")
            // Background work does not count for advanceUntilIdle: move the clock past the old writer's stop.
            advanceTimeBy(STOPPING_MS * 2)
            runCurrent()
            assertEquals(1, library.mostWriters)
            assertEquals(2, library.started)
        }

    @Test
    fun aDownloadCancelledWhileWaitingStillHoldsBackTheNextOne() =
        runTest {
            val store = store()
            store.download(reciter)
            runCurrent()
            // The second download is cancelled while it waits for the first, still stopping; the third must wait too.
            store.cancel(reciter)
            store.download(reciter)
            runCurrent()
            store.cancel(reciter)
            store.download(reciter)
            runCurrent()
            assertEquals(1, library.writers, "the third download started beside the first")
            advanceTimeBy(STOPPING_MS * 2)
            runCurrent()
            assertEquals(1, library.mostWriters)
            assertEquals(2, library.started, "the cancelled second download should never have started")
        }

    @Test
    fun aSecondDownloadWhileOneRunsStartsNothing() =
        runTest {
            val store = store()
            store.download(reciter)
            store.download(reciter)
            runCurrent()
            assertEquals(1, library.started)
            store.cancel(reciter)
            runCurrent()
            assertFalse(shown().active)
        }

    @Test
    fun aFileFinishedJustBeforeACancelIsCountedOnceTheWriterStops() =
        runTest {
            val disk = UnreportedLibrary()
            val store = store(disk)
            store.download(reciter)
            runCurrent()
            // The writer renamed a whole file, but its report never reached the store before the cancel.
            disk.onDisk = mapOf(1 to 3)
            store.cancel(reciter)
            runCurrent()
            assertEquals(DownloadState(mapOf(1 to 3)), shown())
        }

    @Test
    fun aRemovalRightAfterACancelIsNotUndoneByTheRecount() =
        runTest {
            // A disk that counts 12 ayahs: a recount published after the removal would show them again.
            val disk = SlowToStopLibrary(InventoryLibrary(folders = null, failing = emptySet()))
            val store = store(disk)
            store.download(reciter)
            runCurrent()
            store.cancel(reciter)
            store.remove(reciter)
            advanceTimeBy(STOPPING_MS * 2)
            runCurrent()
            assertEquals(1, disk.mostWriters)
            assertEquals(DownloadState(), shown())
        }

    @Test
    fun surahsAreDownloadedOneAfterTheOtherInTheOrderAskedFor() =
        runTest {
            val disk = SurahLibrary()
            val store = store(disk)
            listOf(18, 1, 36).forEach { store.download(reciter, it) }
            runCurrent()
            assertEquals(listOf(18), disk.started)
            assertEquals(listOf(18, 1, 36), shown().queue)
            disk.finish(18)
            runCurrent()
            assertTrue(shown().has(18))
            // The one under way is stopped, and the one behind it takes its place.
            store.cancel(reciter, 1)
            runCurrent()
            assertEquals(listOf(18, 1, 36), disk.started)
            disk.finish(36)
            runCurrent()
            assertEquals(DownloadState(mapOf(18 to 110, 36 to 83)), shown())

            store.remove(reciter, 18)
            runCurrent()
            assertEquals(DownloadState(mapOf(36 to 83)), shown())
        }

    @Test
    fun aSurahAskedForDuringAWholeDownloadComesNextAndTheRestFollows() =
        runTest {
            val disk = SurahLibrary()
            val store = store(disk)
            store.download(reciter)
            runCurrent()
            store.download(reciter, 36)
            store.download(reciter, 18)
            Surahs.all.forEach {
                disk.finish(it.number)
                runCurrent()
            }
            assertEquals(listOf(1, 36, 18, 2, 3), disk.started.take(5))
            assertEquals(TOTAL_SURAHS, disk.started.size)
            assertEquals(TOTAL_SURAHS, shown().surahs)
            assertFalse(shown().active)
        }

    @Test
    fun aVoiceWithSomeSurahsIsCompleteWithThoseAlone() =
        runTest {
            val talib = Reciters.require("saleh-talib")
            val disk = SurahLibrary()
            val store = store(disk)
            // He did not record the second: asking for it starts nothing.
            store.download(talib, 2)
            runCurrent()
            assertEquals(emptyList(), disk.started)
            store.download(talib)
            talib.surahs.forEach {
                disk.finish(it)
                runCurrent()
            }
            assertEquals(talib.surahs, disk.started)
            val status = state.value.downloads.getValue(talib)
            assertTrue(status.complete)
            assertFalse(status.active)
        }

    @Test
    fun aFailureStopsTheQueueAndMarksTheSurahsAskedFor() =
        runTest {
            val disk = SurahLibrary()
            val store = store(disk)
            store.download(reciter, 18)
            store.download(reciter, 36)
            runCurrent()
            disk.fail(18)
            runCurrent()
            assertEquals(DownloadState(failed = true, failedSurahs = setOf(18, 36)), shown())
            // Trying one again leaves the other marked.
            store.download(reciter, 36)
            runCurrent()
            assertEquals(setOf(18), shown().failedSurahs)
            disk.finish(36)
            runCurrent()
            assertEquals(DownloadState(mapOf(36 to 83), failedSurahs = setOf(18)), shown())
        }

    @Test
    fun allOfAQueueHasOneBackgroundTimeThatEndsWithIt() =
        runTest {
            val disk = SurahLibrary()
            var begun = 0
            var running = 0
            val store =
                ListeningStore(disk, backgroundScope, state) { block ->
                    begun++
                    running++
                    try {
                        block()
                    } finally {
                        running--
                    }
                }

            fun ask() = listOf(18, 36).forEach { store.download(reciter, it) }
            ask()
            runCurrent()
            disk.finish(18)
            runCurrent()
            assertEquals(listOf(1, 1), listOf(begun, running), "the app could be stopped between two surahs")
            disk.finish(36)
            runCurrent()
            assertEquals(0, running, "after the last surah")

            store.remove(reciter)
            runCurrent()
            store.download(reciter, 1)
            runCurrent()
            assertEquals(1, running)
            store.cancel(reciter)
            runCurrent()
            assertEquals(0, running, "after the reader stopped the download")

            store.download(reciter, 1)
            runCurrent()
            disk.fail(1)
            runCurrent()
            assertEquals(0, running, "after the download failed")
            assertEquals(3, begun)
        }

    @Test
    fun aQueueTriedAgainAtTheReturnGoesOnWithoutAFailure() =
        runTest {
            val disk = SurahLibrary()
            val back = CompletableDeferred<Unit>()
            val store =
                ListeningStore(disk, backgroundScope, state) { work ->
                    work() || back.await().let { work() }
                }
            listOf(18, 36, 1).forEach { store.download(reciter, it) }
            runCurrent()
            disk.finish(18)
            runCurrent()
            disk.fail(36)
            runCurrent()
            assertEquals(listOf(36, 1), shown().queue)
            assertFalse(shown().failed, "a failure shows although it is tried again")
            // A surah the reader took out meanwhile stays out.
            store.cancel(reciter, 1)
            back.complete(Unit)
            runCurrent()
            disk.finish(36)
            runCurrent()
            assertEquals(listOf(18, 36, 36), disk.started)
            assertEquals(DownloadState(mapOf(18 to 110, 36 to 83)), shown())
        }

    @Test
    fun aCountTakenBeforeASurahWasDeletedNeverBringsItBack() =
        runTest {
            val disk = SurahLibrary()
            val store = store(disk)
            store.download(reciter, 18)
            store.download(reciter, 36)
            disk.finish(18)
            runCurrent()
            // The count after the stop is asked for while the surah is being deleted, and answers last.
            disk.removing = CompletableDeferred()
            disk.counting = CompletableDeferred()
            store.remove(reciter, 18)
            store.cancel(reciter, 36)
            runCurrent()
            disk.removing?.complete(Unit)
            runCurrent()
            disk.counting?.complete(Unit)
            runCurrent()
            assertEquals(DownloadState(), shown())
        }

    @Test
    fun aSurahAskedForWhileTheRecitationIsDeletedIsDownloadedAfterIt() =
        runTest {
            val disk = SurahLibrary()
            val store = store(disk)
            store.download(reciter, 18)
            disk.finish(18)
            disk.finish(36)
            runCurrent()
            disk.removing = CompletableDeferred()
            store.remove(reciter)
            store.download(reciter, 36)
            runCurrent()
            assertEquals(listOf(18), disk.started)
            disk.removing?.complete(Unit)
            runCurrent()
            assertEquals(DownloadState(mapOf(36 to 83)), shown())
        }

    @Test
    fun aDeletionThatFailedSaysSoUntilOneWorks() =
        runTest {
            val disk = SurahLibrary()
            val store = store(disk)
            store.download(reciter, 18)
            disk.finish(18)
            runCurrent()
            disk.removing = CompletableDeferred<Unit>().apply { completeExceptionally(IllegalStateException("Busy")) }
            store.remove(reciter, 18)
            runCurrent()
            assertEquals(DownloadState(mapOf(18 to 110), removalFailed = true), shown())
            disk.removing = null
            store.remove(reciter, 18)
            runCurrent()
            assertEquals(DownloadState(), shown())
        }

    @Test
    fun theInventoryCountsOnlyTheRecitersWithAFolder() =
        runTest {
            val husary = Reciters.require("husary")
            val alafasy = Reciters.require("alafasy")
            val disk =
                InventoryLibrary(folders = setOf("husary", "alafasy", "recent", "timing"), failing = setOf("alafasy"))
            store(disk)
            runCurrent()
            assertEquals(listOf("alafasy", "husary"), disk.counted.sorted())
            val downloads = state.value.downloads
            assertEquals(Reciters.all.size, downloads.size)
            assertEquals(DownloadState(mapOf(2 to 12)), downloads.getValue(husary))
            // A count that fails still shows as failed.
            assertEquals(DownloadState(failed = true), downloads.getValue(alafasy))
            assertTrue(
                (Reciters.all - husary - alafasy).all {
                    downloads.getValue(it) ==
                        DownloadState(total = it.ayahCount)
                },
            )
        }

    @Test
    fun withoutTheListingEveryReciterIsCounted() =
        runTest {
            val disk = InventoryLibrary(folders = null, failing = emptySet())
            store(disk)
            runCurrent()
            assertEquals(Reciters.all.map { it.id }.sorted(), disk.counted.sorted())
            assertTrue(
                state.value.downloads.values
                    .all { it.saved == mapOf(2 to 12) && !it.active && !it.failed },
            )
        }
}

private const val STOPPING_MS = 1_000L

/**
 * A download that writes until it is cancelled and then still needs a moment to stop, as a per-surah reciter's
 * `.part` file is written and cleaned up outside any suspension point. It counts the writers alive at once.
 */
private class SlowToStopLibrary(
    library: ListeningLibrary,
) : ListeningLibrary by library {
    var writers = 0
        private set
    var mostWriters = 0
        private set
    var started = 0
        private set

    override suspend fun download(
        reciter: String,
        surah: Int,
        progress: suspend (SurahProgress) -> Unit,
    ) {
        started++
        writers++
        mostWriters = maxOf(mostWriters, writers)
        try {
            awaitCancellation()
        } finally {
            withContext(NonCancellable) { delay(STOPPING_MS) }
            writers--
        }
    }
}

/** A disk where each surah arrives, or fails, when the test says so. */
private class SurahLibrary : ListeningLibrary by TestLibrary() {
    val started = mutableListOf<Int>()
    private val saved = mutableMapOf<Int, Int>()
    private val arrivals = mutableMapOf<Int, CompletableDeferred<Unit>>()

    /** What the next deletions wait for. */
    var removing: CompletableDeferred<Unit>? = null

    /** What the next counts wait for before they answer with what they read. */
    var counting: CompletableDeferred<Unit>? = null

    fun finish(surah: Int) {
        arrival(surah).complete(Unit)
    }

    /** The next attempt starts over. */
    fun fail(surah: Int) {
        arrivals.remove(surah)?.completeExceptionally(IllegalStateException("Disconnected"))
    }

    private fun arrival(surah: Int) = arrivals.getOrPut(surah) { CompletableDeferred() }

    override suspend fun downloaded(reciter: String): Map<Int, Int> {
        val read = saved.toMap()
        counting?.await()
        return read
    }

    override suspend fun download(
        reciter: String,
        surah: Int,
        progress: suspend (SurahProgress) -> Unit,
    ) {
        started += surah
        arrival(surah).await()
        saved[surah] = Surahs.all[surah - 1].ayahCount
        progress(SurahProgress(saved.getValue(surah), 1f))
    }

    override suspend fun remove(reciter: String) {
        removing?.await()
        saved.clear()
    }

    override suspend fun remove(
        reciter: String,
        surah: Int,
    ) {
        removing?.await()
        saved -= surah
    }
}

/** A disk with the reciter folders [folders] (null: the listing fails), where counting [failing] fails. */
private class InventoryLibrary(
    private val folders: Set<String>?,
    private val failing: Set<String>,
) : ListeningLibrary by TestLibrary() {
    val counted = mutableListOf<String>()

    override suspend fun reciterFolders(): Set<String> = folders ?: error("No listing")

    override suspend fun downloaded(reciter: String): Map<Int, Int> {
        counted += reciter
        check(reciter !in failing) { "Unreadable" }
        return mapOf(2 to 12)
    }
}

/** A download that writes files without reporting them, as one cancelled between a rename and its report. */
private class UnreportedLibrary : ListeningLibrary by TestLibrary() {
    var onDisk = emptyMap<Int, Int>()

    override suspend fun downloaded(reciter: String) = onDisk

    override suspend fun download(
        reciter: String,
        surah: Int,
        progress: suspend (SurahProgress) -> Unit,
    ) = awaitCancellation()
}
