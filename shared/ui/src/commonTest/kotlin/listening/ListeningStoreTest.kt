package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.data.listening.ListeningLibrary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ListeningStoreTest {
    private val library = SlowToStopLibrary(TestLibrary())
    private val reciter = Reciters.all.first()

    @Test
    fun aDownloadResumedRightAfterACancelWaitsForTheCancelledWriter() =
        runTest {
            val state = MutableStateFlow(ListeningState())
            val store = ListeningStore(library, backgroundScope, state)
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
            val state = MutableStateFlow(ListeningState())
            val store = ListeningStore(library, backgroundScope, state)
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
            val state = MutableStateFlow(ListeningState())
            val store = ListeningStore(library, backgroundScope, state)
            store.download(reciter)
            store.download(reciter)
            runCurrent()
            assertEquals(1, library.started)
            store.cancel(reciter)
            runCurrent()
            assertFalse(
                state.value.downloads
                    .getValue(reciter)
                    .active,
            )
        }

    @Test
    fun aFileFinishedJustBeforeACancelIsCountedOnceTheWriterStops() =
        runTest {
            val disk = UnreportedLibrary()
            val state = MutableStateFlow(ListeningState())
            val store = ListeningStore(disk, backgroundScope, state)
            store.download(reciter)
            runCurrent()
            // The writer renamed a whole file, but its report never reached the store before the cancel.
            disk.onDisk = 3
            store.cancel(reciter)
            runCurrent()
            assertEquals(DownloadState(count = 3), state.value.downloads.getValue(reciter))
        }

    @Test
    fun aRemovalRightAfterACancelIsNotUndoneByTheRecount() =
        runTest {
            // A disk that counts 12 ayahs: a recount published after the removal would show them again.
            val disk = SlowToStopLibrary(InventoryLibrary(folders = null, failing = emptySet()))
            val state = MutableStateFlow(ListeningState())
            val store = ListeningStore(disk, backgroundScope, state)
            store.download(reciter)
            runCurrent()
            store.cancel(reciter)
            store.remove(reciter)
            advanceTimeBy(STOPPING_MS * 2)
            runCurrent()
            assertEquals(1, disk.mostWriters)
            assertEquals(DownloadState(), state.value.downloads.getValue(reciter))
        }

    @Test
    fun theInventoryCountsOnlyTheRecitersWithAFolder() =
        runTest {
            val husary = Reciters.require("husary")
            val alafasy = Reciters.require("alafasy")
            val disk =
                InventoryLibrary(folders = setOf("husary", "alafasy", "recent", "timing"), failing = setOf("alafasy"))
            val state = MutableStateFlow(ListeningState())
            ListeningStore(disk, backgroundScope, state)
            runCurrent()
            assertEquals(listOf("alafasy", "husary"), disk.counted.sorted())
            val downloads = state.value.downloads
            assertEquals(Reciters.all.size, downloads.size)
            assertEquals(DownloadState(count = 12), downloads.getValue(husary))
            // A count that fails still shows as failed.
            assertEquals(DownloadState(failed = true), downloads.getValue(alafasy))
            assertTrue((Reciters.all - husary - alafasy).all { downloads.getValue(it) == DownloadState() })
        }

    @Test
    fun withoutTheListingEveryReciterIsCounted() =
        runTest {
            val disk = InventoryLibrary(folders = null, failing = emptySet())
            val state = MutableStateFlow(ListeningState())
            ListeningStore(disk, backgroundScope, state)
            runCurrent()
            assertEquals(Reciters.all.map { it.id }.sorted(), disk.counted.sorted())
            assertTrue(
                state.value.downloads.values
                    .all { it == DownloadState(count = 12) },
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
        progress: suspend (Int) -> Unit,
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

/** A disk with the reciter folders [folders] (null: the listing fails), where counting [failing] fails. */
private class InventoryLibrary(
    private val folders: Set<String>?,
    private val failing: Set<String>,
) : ListeningLibrary by TestLibrary() {
    val counted = mutableListOf<String>()

    override suspend fun reciterFolders(): Set<String> = folders ?: error("No listing")

    override suspend fun downloaded(reciter: String): Int {
        counted += reciter
        check(reciter !in failing) { "Unreadable" }
        return 12
    }
}

/** A download that writes files without reporting them, as one cancelled between a rename and its report. */
private class UnreportedLibrary : ListeningLibrary by TestLibrary() {
    var onDisk = 0

    override suspend fun downloaded(reciter: String): Int = onDisk

    override suspend fun download(
        reciter: String,
        progress: suspend (Int) -> Unit,
    ) = awaitCancellation()
}
