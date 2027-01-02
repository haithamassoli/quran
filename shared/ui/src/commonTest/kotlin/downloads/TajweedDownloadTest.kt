package com.haithamassoli.aywabayan.ui.downloads

import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.data.mushaf.SavedFonts
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class TajweedDownloadTest {
    @Test
    fun aDeletionWaitsForTheWriteOfTheDownloadItStops() =
        runTest {
            val files = TestTajweedFiles()
            val download = TajweedDownload(files, backgroundScope) { it() }
            download.download()
            runCurrent()
            assertTrue(download.status.value.active)

            // Stopped and deleted while a page is being written, as two quick taps do.
            download.cancel()
            download.remove()
            runCurrent()
            assertFalse(files.removed, "the pages were deleted under the download still writing them")

            files.write.complete(Unit)
            runCurrent()
            assertTrue(files.removed)
            assertEquals(TajweedStatus(), download.status.value, "a deleted mushaf still counted")
        }

    @Test
    fun aDownloadThatFailsKeepsItsPagesAndGoesOnWhenAskedAgain() =
        runTest {
            val files = TestTajweedFiles()
            val download = TajweedDownload(files, backgroundScope) { it() }
            files.write.completeExceptionally(IllegalStateException("offline"))
            download.download()
            runCurrent()
            assertEquals(TajweedStatus(SavedFonts(1, 10), failed = true), download.status.value)

            files.write = CompletableDeferred(Unit)
            download.download()
            runCurrent()
            assertTrue(download.status.value.complete)
            assertFalse(download.status.value.failed || download.status.value.active)
        }

    @Test
    fun aDeletionThatFailsShowsThePagesLeftAndADownloadMayFollowIt() =
        runTest {
            val files = TestTajweedFiles()
            val download = TajweedDownload(files, backgroundScope) { it() }
            files.write.complete(Unit)
            download.download()
            runCurrent()

            files.removal = { throw IllegalStateException("denied") }
            download.remove()
            runCurrent()
            val all = SavedFonts(Mushaf.PAGE_COUNT, 10L * Mushaf.PAGE_COUNT)
            assertEquals(TajweedStatus(all, removalFailed = true), download.status.value)

            // Asked for while the deletion still runs, the download starts once it has ended.
            val gate = CompletableDeferred<Unit>()
            files.removal = { gate.await() }
            download.remove()
            runCurrent()
            download.download()
            runCurrent()
            assertFalse(files.removed)
            gate.complete(Unit)
            runCurrent()
            assertTrue(files.removed)
            assertEquals(TajweedStatus(all), download.status.value)
        }

    @Test
    fun aMushafWithChangedPagesCanStillBeAskedForAgain() {
        val status = TajweedStatus(SavedFonts(Mushaf.PAGE_COUNT - 1, 10, changed = 1))
        assertFalse(status.complete, "the row would offer nothing but the deletion")
        assertTrue(status.onlyChangedLeft)
    }
}

/** One page is there at once, the rest after [write], which a cancel cannot interrupt, as a write to the disk. */
internal class TestTajweedFiles : TajweedFiles {
    var write = CompletableDeferred<Unit>()
    var removal: suspend () -> Unit = {}
    var removed = false
        private set
    private var saved = SavedFonts()

    override suspend fun saved() = saved

    override suspend fun download(progress: suspend (SavedFonts) -> Unit) {
        saved = SavedFonts(1, 10)
        progress(saved)
        withContext(NonCancellable) { write.await() }
        saved = SavedFonts(Mushaf.PAGE_COUNT, 10L * Mushaf.PAGE_COUNT)
        progress(saved)
    }

    override suspend fun remove() {
        removal()
        removed = true
        saved = SavedFonts()
    }
}
