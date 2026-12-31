package com.haithamassoli.aywabayan.data.pack

import com.haithamassoli.aywabayan.data.sqlite.ReadOnlyDatabase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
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
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.time.Duration.Companion.seconds

class PackDispatcherTest {
    /** The threads of `Dispatchers.IO` never end on iOS and wake ten times a second each. */
    @Test
    fun thePackIsNotReadOnThreadsOfDispatchersIo() =
        runBlocking {
            val threads = mutableListOf<String>()
            val files =
                BundledPackFiles(
                    object : BundledPack {
                        override suspend fun read(path: String): ByteArray? = null.also { threads += thread() }
                    },
                )
            files.lineImage(1, 1)
            val database = ReadOnlyDatabase { ":memory:" }
            database.read { threads += thread() }
            database.close()

            assertEquals(2, threads.size)
            threads.forEach { assertFalse(it.startsWith("Dispatchers.IO"), "Read on $it") }
        }

    /** The system's pool stops at 64 threads: with all of them waiting on files, nothing would be computed. */
    @Test
    fun manyWaitingReadsLeaveThreadsForComputing() =
        runBlocking {
            val file = dispatch_semaphore_create(0)
            val reads =
                List(WAITING_READS) {
                    launch(packDispatcher) { dispatch_semaphore_wait(file, DISPATCH_TIME_FOREVER) }
                }
            val computed = CompletableDeferred<Unit>()
            val computing = launch(Dispatchers.Default) { computed.complete(Unit) }
            // Awaits the result and not the coroutine: without a thread, one that is cancelled does not end either, and
            // the test would hang instead of failing.
            val inTime = withTimeoutOrNull(10.seconds) { computed.await() }
            repeat(WAITING_READS) { dispatch_semaphore_signal(file) }
            (reads + computing).joinAll()
            assertNotNull(inTime, "Nothing was computed while $WAITING_READS reads waited")
        }

    @OptIn(ObsoleteWorkersApi::class)
    private fun thread() = Worker.current.name

    private companion object {
        const val WAITING_READS = 100
    }
}
