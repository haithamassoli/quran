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
