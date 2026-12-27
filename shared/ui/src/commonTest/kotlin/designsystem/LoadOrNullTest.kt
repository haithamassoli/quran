package com.haithamassoli.aywabayan.ui.designsystem

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.fail

class LoadOrNullTest {
    @Test
    fun onlyFailuresAreReported() =
        runTest {
            val failures = mutableListOf<Exception>()
            val failure = IllegalStateException("missing page")

            assertEquals("page", attemptOrNull({ "page" }) { failures.add(it) })
            assertNull(attemptOrNull<String>({ throw failure }) { failures.add(it) })
            assertEquals(listOf<Exception>(failure), failures)
        }

    @Test
    fun cancellationStillStopsTheCaller() =
        runTest {
            val cancellation = CancellationException("sheet closed")
            val thrown =
                assertFailsWith<CancellationException> {
                    attemptOrNull<Unit>({ throw cancellation }) { fail("Cancellation is not a load failure") }
                }
            assertSame(cancellation, thrown)
        }

    /** A page whose colours were chosen anew must not take the failure of those before for its own. */
    @Test
    fun aLoadThatWasLeftBeforeItFailedAnswersNobody() =
        runTest {
            val connectionLost = CompletableDeferred<Unit>()
            val answers = mutableListOf<String?>()
            val load =
                launch {
                    val answer =
                        attemptOrNull<String>({
                            withContext(NonCancellable) { connectionLost.await() }
                            error("offline")
                        }) { fail("Nobody waits for it") }
                    answers += answer
                }
            runCurrent()
            load.cancel()
            connectionLost.complete(Unit)
            load.join()
            assertEquals(emptyList(), answers)
        }
}
