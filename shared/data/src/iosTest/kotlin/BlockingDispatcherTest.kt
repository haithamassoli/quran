package com.haithamassoli.aywabayan.data

import androidx.room3.Room
import com.haithamassoli.aywabayan.data.db.AyWaBayanDatabase
import com.haithamassoli.aywabayan.data.db.buildAyWaBayanDatabase
import com.haithamassoli.aywabayan.data.network.httpClient
import io.ktor.client.request.get
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import platform.darwin.DISPATCH_TIME_FOREVER
import platform.darwin.dispatch_semaphore_create
import platform.darwin.dispatch_semaphore_signal
import platform.darwin.dispatch_semaphore_wait
import kotlin.native.concurrent.ObsoleteWorkersApi
import kotlin.native.concurrent.Worker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class BlockingDispatcherTest {
    /** The system's pool stops at 64 threads: with all of them waiting on files, no page would be decoded. */
    @Test
    fun manyWaitingCallsLeaveThreadsForComputing() =
        runBlocking {
            val file = dispatch_semaphore_create(0)
            val calls =
                List(WAITING_CALLS) {
                    launch(blockingDispatcher) { dispatch_semaphore_wait(file, DISPATCH_TIME_FOREVER) }
                }
            val computed = CompletableDeferred<Unit>()
            val computing = launch(Dispatchers.Default) { computed.complete(Unit) }
            // Awaits the result and not the coroutine: without a thread, one that is cancelled does not end either, and
            // the test would hang instead of failing.
            val inTime = withTimeoutOrNull(10.seconds) { computed.await() }
            repeat(WAITING_CALLS) { dispatch_semaphore_signal(file) }
            (calls + computing).joinAll()
            assertNotNull(inTime, "Nothing was computed while $WAITING_CALLS calls waited")
        }

    /**
     * Room and Ktor choose `Dispatchers.IO` when they are not told otherwise, and its threads never end. There must be
     * none at all, whichever test ran before in this process: one that an earlier test left behind is the same mistake.
     */
    @Test
    fun theDatabaseAndTheNetworkStartNoWorkerOfDispatchersIo() =
        runBlocking {
            val database = Room.inMemoryDatabaseBuilder<AyWaBayanDatabase>().buildAyWaBayanDatabase()
            val client = httpClient { }
            try {
                database.bookmarkDao().observeAll().first()
                // Nothing listens there: the call only has to go through the engine.
                assertTrue(runCatching { client.get("http://127.0.0.1:1") }.isFailure)
            } finally {
                client.close()
                database.close()
            }
            assertEquals(emptyList(), workersOfDispatchersIo())
        }

    @OptIn(ObsoleteWorkersApi::class, ExperimentalStdlibApi::class)
    private fun workersOfDispatchersIo() =
        Worker.activeWorkers.map { it.name }.filter { it.startsWith("Dispatchers.IO") }

    private companion object {
        const val WAITING_CALLS = 100
    }
}
