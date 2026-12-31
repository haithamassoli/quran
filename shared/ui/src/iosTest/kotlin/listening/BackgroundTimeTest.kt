package com.haithamassoli.aywabayan.ui.listening

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import platform.Foundation.NSNotificationCenter
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIBackgroundTaskIdentifier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** iOS ends an app that holds a task beyond its time, and a test process has no app: the system is a double here. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class BackgroundTimeTest {
    private val held = mutableSetOf<UIBackgroundTaskIdentifier>()
    private var begun = 0
    private var expire: () -> Unit = {}
    private val task =
        BackgroundTask(
            request = { expired ->
                expire = expired
                (++begun).toULong().also(held::add)
            },
            giveBack = { check(held.remove(it)) { "Given back twice" } },
            onExpired = {},
        )

    @Test
    fun theTaskEndsWithTheWorkHoweverItEnds() =
        runTest {
            assertTrue(inBackgroundTime(task) { held.size == 1 })
            assertEquals(0, held.size, "after the work was done")

            assertFalse(inBackgroundTime(task) { false }, "a failure in front of the reader")
            assertEquals(0, held.size, "after it failed")

            runCatching { inBackgroundTime(task) { error("Broken") } }
            assertEquals(0, held.size, "after it threw")

            val work = launch { inBackgroundTime(task) { awaitCancellation() } }
            runCurrent()
            assertEquals(1, held.size)
            work.cancel()
            runCurrent()
            assertEquals(0, held.size, "after it was cancelled")
        }

    @Test
    fun theTaskIsGivenBackWhenItsTimeIsOverAndAskedForAgainAtTheReturn() =
        runTest {
            val arrived = CompletableDeferred<Boolean>()
            val work = launch { inBackgroundTime(task) { arrived.await() } }
            runCurrent()
            expire()
            assertEquals(0, held.size, "iOS ends an app that keeps the task now")

            comeBack()
            assertEquals(1, held.size, "leaving a second time has no time")
            arrived.complete(true)
            runCurrent()
            assertTrue(work.isCompleted)
            assertEquals(0, held.size)

            comeBack()
            assertEquals(2, begun, "a task began with nothing left to do")
        }

    @Test
    fun workThatFailsWhileTheReaderIsAwayIsTriedOnceMoreAtTheReturn() =
        runTest {
            val tries = mutableListOf<CompletableDeferred<Boolean>>()
            val work = async { inBackgroundTime(task) { CompletableDeferred<Boolean>().also(tries::add).await() } }
            runCurrent()
            leave()
            tries[0].complete(false)
            runCurrent()
            assertEquals(1, tries.size, "tried again with nobody there")
            assertEquals(0, held.size, "nothing is under way")

            comeBack()
            runCurrent()
            assertEquals(2, tries.size)
            assertEquals(1, held.size)
            // The reader is there now, and the connection still is not.
            tries[1].complete(false)
            assertFalse(work.await())
            assertEquals(2, tries.size)
            assertEquals(0, held.size)
        }

    @Test
    fun workCutOffWhileTheAppWasStoppedIsTriedOnceMoreToo() =
        runTest {
            val tries = mutableListOf<CompletableDeferred<Boolean>>()
            val work = async { inBackgroundTime(task) { CompletableDeferred<Boolean>().also(tries::add).await() } }
            runCurrent()
            leave()
            expire()
            comeBack()
            tries[0].complete(false)
            runCurrent()
            tries[1].complete(true)
            assertTrue(work.await())
        }

    @Test
    fun workStoppedWhileItWaitsForTheReaderNeverComesBack() =
        runTest {
            var tries = 0
            val lost = CompletableDeferred<Boolean>()
            val work =
                launch {
                    inBackgroundTime(task) {
                        if (tries++ > 0) awaitCancellation()
                        lost.await()
                    }
                }
            runCurrent()
            leave()
            lost.complete(false)
            runCurrent()
            work.cancel()
            runCurrent()
            comeBack()
            runCurrent()
            assertEquals(1, tries)
            assertEquals(0, held.size)
        }

    private fun leave() = post(UIApplicationDidEnterBackgroundNotification)

    private fun comeBack() = post(UIApplicationWillEnterForegroundNotification)

    private fun post(name: String?) = NSNotificationCenter.defaultCenter.postNotificationName(name, null)
}
