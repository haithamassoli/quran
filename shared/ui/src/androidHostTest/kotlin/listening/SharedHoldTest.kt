package com.haithamassoli.aywabayan.ui.listening

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The one job that keeps the app running for all the downloads under way. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class SharedHoldTest {
    private val hold = SharedHold()
    private val told = mutableListOf<String>()

    private fun TestScope.download(until: CompletableDeferred<Boolean>) =
        backgroundScope.async {
            val claim = {
                told += "claimed"
                val release: () -> Unit = { told += "released" }
                release
            }
            hold.during(claim) { until.await() }
        }

    @Test
    fun isGivenBackAfterTheLastDownloadHoweverItEnds() =
        runTest {
            val tafsir = CompletableDeferred<Boolean>()
            val first = download(tafsir)
            val second = download(CompletableDeferred())
            runCurrent()
            tafsir.complete(true)
            assertTrue(first.await())
            assertEquals(listOf("claimed"), told, "the second download goes on")

            // As the reader stops it.
            second.cancel()
            runCurrent()
            assertEquals(listOf("claimed", "released"), told)
        }

    @Test
    fun isClaimedAgainForTheNextDownload() =
        runTest {
            repeat(2) { download(CompletableDeferred(false)).await() }
            assertEquals(listOf("claimed", "released", "claimed", "released"), told)
        }
}
