package com.haithamassoli.aywabayan.data.study

import app.cash.turbine.test
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * [DefaultDownloadedTafsirRepository] on real files and real SQLite: synthetic databases in temporary folders,
 * with [FaultyTafsirFiles] for the failures a disk rarely produces on demand and for holding a copy midway.
 * The waits are on explicit signals, never on time.
 */
class DefaultDownloadedTafsirRepositoryTest {
    private val sourceDirectory = TafsirFixtures.directory()
    private val storageDirectory = TafsirFixtures.directory()
    private val files = FaultyTafsirFiles()
    private val ayah = AyahKey(1, 1)

    private fun CoroutineScope.repository(
        source: TafsirSource = DirectoryTafsirSource(files) { sourceDirectory.path },
        directory: suspend () -> String = { storageDirectory.path },
    ) = DefaultDownloadedTafsirRepository(
        storage = DownloadedTafsirStorage(directory, files),
        source = source,
        files = files,
        // A supervisor, as in the app: a failed install stays with the caller that awaits it.
        scope = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext[Job])),
    )

    private fun DefaultDownloadedTafsirRepository.stateOf(slug: String) =
        tafsirs.value.first { it.first.slug == slug }.second

    private fun installed(slug: String) = File(storageDirectory, "$slug.db")

    private fun entry(slug: String): TafsirEntry {
        val tafsir = requireNotNull(DownloadableTafsirs.find(slug))
        val id = -(DownloadableTafsirs.all.indexOf(tafsir) + 1)
        return TafsirEntry(TafsirBook(id, slug, tafsir.nameArabic, tafsir.authorArabic), "$slug 1:1")
    }

    @Test
    fun failedRequestRemovesTheStagedDatabaseAndOffersAnotherAttempt() =
        runTest {
            val bundled = DirectoryTafsirSource(files) { sourceDirectory.path }
            val source =
                WahyTafsirSource(bundled) { _, number ->
                    if (number == 2) throw TafsirOperationException(TafsirOperationException.Reason.Network, "offline")
                    """{"1":{"t":"first"}}"""
                }
            val repository = backgroundScope.repository(source)
            val error = assertFailsWith<TafsirOperationException> { repository.download("samani") }
            assertEquals(TafsirOperationException.Reason.Network, error.reason)
            assertEquals(TafsirDownloadState.NotDownloaded, repository.stateOf("samani"))
            assertTrue(storageDirectory.listFiles().orEmpty().isEmpty())
        }

    // Start-up

    @Test
    fun installedBooksAreFoundAtStartUp() =
        runTest {
            TafsirFixtures.create(storageDirectory, JALALAYN)
            val repository = backgroundScope.repository()

            assertEquals(listOf(entry(JALALAYN)), repository.downloadedTafsirs(ayah).entries)
            assertEquals(TafsirDownloadState.Downloaded, repository.stateOf(JALALAYN))
            // What the file takes, not the catalog's estimate: the downloads screen adds it up.
            assertEquals(installed(JALALAYN).length(), repository.bytes(JALALAYN))
            assertEquals(0, repository.bytes(NASAFI))
        }

    @Test
    fun onlyTheNamedBooksAreReadWhenSlugsAreGiven() =
        runTest {
            TafsirFixtures.create(storageDirectory, JALALAYN)
            TafsirFixtures.create(storageDirectory, NASAFI)
            File(storageDirectory, "$MUQATIL.db").writeText("not a database")
            val repository = backgroundScope.repository()

            assertEquals(
                DownloadedTafsirTexts(listOf(entry(NASAFI))),
                repository.downloadedTafsirs(ayah, slugs = setOf(NASAFI)),
            )
            assertEquals(2, repository.downloadedTafsirs(ayah).entries.size)
        }

    @Test
    fun wrongFilesAreKeptAsDamagedAndLeftoversRemovedAtStartUp() =
        runTest {
            File(storageDirectory, "$MUQATIL.db").writeText("not a database")
            TafsirFixtures.create(storageDirectory, NASAFI, metaSlug = RAZI)
            TafsirFixtures.create(storageDirectory, RAZI, withTexts = false)
            TafsirFixtures.create(storageDirectory, JALALAYN, fileName = "$JALALAYN.db.tmp")
            val repository = backgroundScope.repository()

            val texts = repository.downloadedTafsirs(ayah)

            assertEquals(emptyList(), texts.entries)
            assertEquals(listOf(MUQATIL, NASAFI, RAZI), texts.issues.map { it.book.slug }.sorted())
            assertTrue(texts.issues.all { it.damaged })
            listOf(MUQATIL, NASAFI, RAZI).forEach {
                assertEquals(TafsirDownloadState.Damaged, repository.stateOf(it), it)
                assertTrue(installed(it).exists(), it)
            }
            assertFalse(File(storageDirectory, "$JALALAYN.db.tmp").exists())
        }

    @Test
    fun aFileThatCannotBeReadAtStartUpIsKept() =
        runTest {
            val file = TafsirFixtures.create(storageDirectory, JALALAYN)
            file.setReadable(false)
            // Running as root reads it anyway; then there is nothing to test.
            if (file.canRead()) return@runTest
            try {
                val repository = backgroundScope.repository()

                val texts = repository.downloadedTafsirs(ayah)
                assertEquals(emptyList(), texts.entries)
                assertEquals(listOf(JALALAYN to false), texts.issues.map { it.book.slug to it.damaged })
                assertEquals(TafsirDownloadState.Downloaded, repository.stateOf(JALALAYN))
                assertTrue(file.exists())
            } finally {
                file.setReadable(true)
            }
        }

    @Test
    fun booksNoSourceHasAreUnavailableAndCannotBeDownloaded() =
        runTest {
            val repository = backgroundScope.repository()
            repository.downloadedTafsirs(ayah)

            assertEquals(TafsirDownloadState.Unavailable, repository.stateOf(JALALAYN))
            val failure = assertFailsWith<TafsirOperationException> { repository.download(JALALAYN) }
            assertEquals(TafsirOperationException.Reason.SourceUnavailable, failure.reason)
            assertTrue(files.copies.isEmpty())
        }

    @Test
    fun aQueryMadeBeforeTheScanEndsWaitsForIt() =
        runTest {
            TafsirFixtures.create(storageDirectory, JALALAYN)
            val scanMayEnd = CompletableDeferred<Unit>()
            val source =
                object : TafsirSource by DirectoryTafsirSource(files, { sourceDirectory.path }) {
                    override suspend fun has(slug: String): Boolean {
                        scanMayEnd.await()
                        return false
                    }
                }
            val repository = backgroundScope.repository(source = source)

            // Before the fix this read the placeholder states and returned nothing.
            val query = async { repository.downloadedTafsirs(ayah) }
            scanMayEnd.complete(Unit)

            assertEquals(listOf(entry(JALALAYN)), query.await().entries)
        }

    @Test
    fun aFailedScanIsRetriedByTheNextCall() =
        runTest {
            TafsirFixtures.create(storageDirectory, JALALAYN)
            var broken = true
            val repository =
                backgroundScope.repository(
                    directory = {
                        check(!broken) { "storage not mounted (test)" }
                        storageDirectory.path
                    },
                )

            assertFailsWith<IllegalStateException> { repository.downloadedTafsirs(ayah) }
            broken = false

            assertEquals(listOf(entry(JALALAYN)), repository.downloadedTafsirs(ayah).entries)
            assertTrue(installed(JALALAYN).exists())
        }

    // Installing

    @Test
    fun downloadingInstallsAReadableBook() =
        runTest {
            TafsirFixtures.create(sourceDirectory, JALALAYN)
            val repository = backgroundScope.repository()

            repository.download(JALALAYN)

            assertEquals(TafsirDownloadState.Downloaded, repository.stateOf(JALALAYN))
            assertEquals(listOf(entry(JALALAYN)), repository.downloadedTafsirs(ayah).entries)
            assertFalse(File(storageDirectory, "$JALALAYN.db.tmp").exists())
        }

    @Test
    fun aFailedCopyLeavesNothingBehindAndCanBeRetried() =
        runTest {
            TafsirFixtures.create(sourceDirectory, JALALAYN)
            val repository = backgroundScope.repository()
            files.failCopyAfterWriting = true

            val failure = assertFailsWith<TafsirOperationException> { repository.download(JALALAYN) }

            assertEquals(TafsirOperationException.Reason.Storage, failure.reason)
            assertEquals(TafsirDownloadState.NotDownloaded, repository.stateOf(JALALAYN))
            assertFalse(installed(JALALAYN).exists())
            assertFalse(File(storageDirectory, "$JALALAYN.db.tmp").exists())

            files.failCopyAfterWriting = false
            repository.download(JALALAYN)
            assertEquals(TafsirDownloadState.Downloaded, repository.stateOf(JALALAYN))
        }

    @Test
    fun aRollBackWhoseSourceLookupFailsStillReleasesTheBook() =
        runTest {
            TafsirFixtures.create(sourceDirectory, JALALAYN)
            val source = FaultySource(DirectoryTafsirSource(files) { sourceDirectory.path })
            val repository = backgroundScope.repository(source = source)
            repository.downloadedTafsirs(ayah)
            files.failCopyAfterWriting = true
            source.failHas = true

            val failure = assertFailsWith<TafsirOperationException> { repository.download(JALALAYN) }

            // The copy's error is the one reported; the roll-back's own is attached to it.
            assertEquals(TafsirOperationException.Reason.Storage, failure.reason)
            assertEquals(listOf("source lookup failed (test)"), failure.suppressedExceptions.map { it.message })
            assertEquals(TafsirDownloadState.NotDownloaded, repository.stateOf(JALALAYN))
            assertFalse(File(storageDirectory, "$JALALAYN.db.tmp").exists())

            files.failCopyAfterWriting = false
            source.failHas = false
            repository.download(JALALAYN)
            assertEquals(TafsirDownloadState.Downloaded, repository.stateOf(JALALAYN))
        }

    @Test
    fun aRollBackRemovesTheTemporaryFileEvenWhenTheStorageFolderCannotBeFoundAgain() =
        runTest {
            TafsirFixtures.create(sourceDirectory, JALALAYN)
            var broken = false
            val repository =
                backgroundScope.repository(
                    directory = {
                        check(!broken) { "storage not mounted (test)" }
                        storageDirectory.path
                    },
                )
            repository.downloadedTafsirs(ayah)
            files.onCopied = { broken = true }
            files.failCopyAfterWriting = true

            val failure = assertFailsWith<TafsirOperationException> { repository.download(JALALAYN) }

            assertEquals(TafsirOperationException.Reason.Storage, failure.reason)
            assertEquals(TafsirDownloadState.NotDownloaded, repository.stateOf(JALALAYN))
            assertFalse(File(storageDirectory, "$JALALAYN.db.tmp").exists())

            files.onCopied = {}
            files.failCopyAfterWriting = false
            broken = false
            repository.download(JALALAYN)
            assertEquals(TafsirDownloadState.Downloaded, repository.stateOf(JALALAYN))
        }

    @Test
    fun aRollBackThatCannotRemoveTheTemporaryFileStillReleasesTheBook() =
        runTest {
            TafsirFixtures.create(sourceDirectory, JALALAYN)
            val repository = backgroundScope.repository()
            repository.downloadedTafsirs(ayah)
            files.failCopyAfterWriting = true
            files.onCopied = { files.failDelete = true }

            val failure = assertFailsWith<TafsirOperationException> { repository.download(JALALAYN) }

            assertEquals(TafsirOperationException.Reason.Storage, failure.reason)
            assertEquals(listOf("delete refused (test)"), failure.suppressedExceptions.map { it.message })
            assertEquals(TafsirDownloadState.NotDownloaded, repository.stateOf(JALALAYN))

            files.onCopied = {}
            files.failCopyAfterWriting = false
            files.failDelete = false
            // The next copy writes over the leftover.
            repository.download(JALALAYN)
            assertEquals(TafsirDownloadState.Downloaded, repository.stateOf(JALALAYN))
            assertFalse(File(storageDirectory, "$JALALAYN.db.tmp").exists())
        }

    @Test
    fun aDamagedBookIsReplacedByDownloadingItAgain() =
        runTest {
            File(storageDirectory, "$JALALAYN.db").writeText("not a database")
            TafsirFixtures.create(sourceDirectory, JALALAYN)
            val repository = backgroundScope.repository()
            repository.downloadedTafsirs(ayah)
            assertEquals(TafsirDownloadState.Damaged, repository.stateOf(JALALAYN))

            repository.download(JALALAYN)

            assertEquals(TafsirDownloadState.Downloaded, repository.stateOf(JALALAYN))
            assertEquals(DownloadedTafsirTexts(listOf(entry(JALALAYN))), repository.downloadedTafsirs(ayah))
        }

    @Test
    fun aFailedReinstallLeavesADamagedBookDamagedAndDeletable() =
        runTest {
            File(storageDirectory, "$JALALAYN.db").writeText("not a database")
            TafsirFixtures.create(sourceDirectory, JALALAYN)
            val repository = backgroundScope.repository()
            repository.downloadedTafsirs(ayah)
            files.failCopyAfterWriting = true

            assertFailsWith<TafsirOperationException> { repository.download(JALALAYN) }

            assertEquals(TafsirDownloadState.Damaged, repository.stateOf(JALALAYN))
            assertEquals("not a database", installed(JALALAYN).readText())
            repository.delete(JALALAYN)
            assertEquals(TafsirDownloadState.NotDownloaded, repository.stateOf(JALALAYN))
            assertFalse(installed(JALALAYN).exists())
        }

    @Test
    fun aReinstallAskedForDuringADeletionWaitsForItAndStartsOnce() =
        runTest {
            installed(JALALAYN).writeText("not a database")
            TafsirFixtures.create(sourceDirectory, JALALAYN)
            val source = FaultySource(DirectoryTafsirSource(files) { sourceDirectory.path })
            val repository = backgroundScope.repository(source)
            repository.downloadedTafsirs(ayah)
            assertEquals(TafsirDownloadState.Damaged, repository.stateOf(JALALAYN))
            files.hold(JALALAYN)

            // The deletion has seen the damaged book and stops at its source lookup.
            source.hold()
            val deletion = launch { repository.delete(JALALAYN) }
            source.lookupStarted.await()
            val reinstall = async { repository.download(JALALAYN) }
            testScheduler.runCurrent()
            assertEquals(TafsirDownloadState.Damaged, repository.stateOf(JALALAYN), "claimed during the deletion")

            source.release()
            deletion.join()
            files.awaitCopyStarted(JALALAYN)
            // The deletion is over and did not overwrite the reinstall, which a second request joins.
            assertTrue(repository.stateOf(JALALAYN) is TafsirDownloadState.Downloading)
            repository.download(JALALAYN)
            files.release(JALALAYN)
            reinstall.await()

            assertEquals(1, files.copies.size)
            assertEquals(TafsirDownloadState.Downloaded, repository.stateOf(JALALAYN))
            assertEquals(DownloadedTafsirTexts(listOf(entry(JALALAYN))), repository.downloadedTafsirs(ayah))
        }

    @Test
    fun aFailedDeletionHandsADamagedBookToTheWaitingReinstallAndCanBeRetried() =
        runTest {
            installed(JALALAYN).writeText("not a database")
            TafsirFixtures.create(sourceDirectory, JALALAYN)
            val source = FaultySource(DirectoryTafsirSource(files) { sourceDirectory.path })
            val repository = backgroundScope.repository(source)
            repository.downloadedTafsirs(ayah)
            files.failDelete = true

            source.hold()
            val deletion = async { runCatching { repository.delete(JALALAYN) } }
            source.lookupStarted.await()
            val reinstall = async { repository.download(JALALAYN) }
            testScheduler.runCurrent()
            assertEquals(TafsirDownloadState.Damaged, repository.stateOf(JALALAYN))
            source.release()

            assertTrue(deletion.await().exceptionOrNull() is TafsirOperationException)
            // The book was left damaged, so the reinstall replaces it.
            reinstall.await()
            assertEquals(TafsirDownloadState.Downloaded, repository.stateOf(JALALAYN))
            assertEquals(DownloadedTafsirTexts(listOf(entry(JALALAYN))), repository.downloadedTafsirs(ayah))

            files.failDelete = false
            repository.delete(JALALAYN)
            assertEquals(TafsirDownloadState.NotDownloaded, repository.stateOf(JALALAYN))
            assertFalse(installed(JALALAYN).exists())
        }

    @Test
    fun aFileOfAnotherBookIsRefused() =
        runTest {
            TafsirFixtures.create(sourceDirectory, JALALAYN, metaSlug = RAZI)
            val repository = backgroundScope.repository()

            val failure = assertFailsWith<TafsirOperationException> { repository.download(JALALAYN) }

            assertEquals(TafsirOperationException.Reason.InvalidFile, failure.reason)
            assertEquals(TafsirDownloadState.NotDownloaded, repository.stateOf(JALALAYN))
            assertFalse(installed(JALALAYN).exists())
        }

    @Test
    fun aDownloadOutlivesTheScreenThatAskedForIt() =
        runTest {
            TafsirFixtures.create(sourceDirectory, JALALAYN)
            val repository = backgroundScope.repository()
            files.hold(JALALAYN)

            val screen = launch { repository.download(JALALAYN) }
            files.awaitCopyStarted(JALALAYN)
            screen.cancelAndJoin()
            files.release(JALALAYN)

            repository.tafsirs.first {
                it.any { (tafsir, state) ->
                    tafsir.slug == JALALAYN &&
                        state == TafsirDownloadState.Downloaded
                }
            }
            assertEquals(listOf(entry(JALALAYN)), repository.downloadedTafsirs(ayah).entries)
        }

    @Test
    fun cancellingADownloadLeavesTheBookAsItWas() =
        runTest {
            TafsirFixtures.create(sourceDirectory, JALALAYN)
            val application = CoroutineScope(Job())
            val repository = application.repository()
            files.hold(JALALAYN)

            val download = launch { repository.download(JALALAYN) }
            files.awaitCopyStarted(JALALAYN)
            application.cancel()
            download.join()
            assertTrue(download.isCancelled)

            assertEquals(TafsirDownloadState.NotDownloaded, repository.stateOf(JALALAYN))
            assertFalse(installed(JALALAYN).exists())
            assertFalse(File(storageDirectory, "$JALALAYN.db.tmp").exists())
        }

    @Test
    fun anInstalledBookIsNotCopiedAgain() =
        runTest {
            TafsirFixtures.create(storageDirectory, JALALAYN)
            TafsirFixtures.create(sourceDirectory, JALALAYN, texts = mapOf(ayah to "other text"))
            val repository = backgroundScope.repository()

            repository.download(JALALAYN)

            assertTrue(files.copies.isEmpty())
            assertEquals(listOf(entry(JALALAYN)), repository.downloadedTafsirs(ayah).entries)
        }

    @Test
    fun repeatedRequestsWaitingBehindAnotherDownloadCopyOnce() =
        runTest {
            listOf(JALALAYN, MUQATIL).forEach { TafsirFixtures.create(sourceDirectory, it) }
            val repository = backgroundScope.repository()
            repository.downloadedTafsirs(ayah)
            files.hold(JALALAYN)

            val first = launch { repository.download(JALALAYN) }
            files.awaitCopyStarted(JALALAYN)
            val queued = List(3) { launch(start = CoroutineStart.UNDISPATCHED) { repository.download(MUQATIL) } }

            assertEquals(TafsirDownloadState.Queued, repository.stateOf(MUQATIL))
            files.release(JALALAYN)
            (queued + first).forEach { it.join() }

            assertEquals(1, files.copies.count { it.endsWith("$MUQATIL.db") })
            assertEquals(TafsirDownloadState.Downloaded, repository.stateOf(MUQATIL))
            assertEquals(TafsirDownloadState.Downloaded, repository.stateOf(JALALAYN))
        }

    // Deleting and reading

    @Test
    fun aDeletionThePlatformRefusesKeepsTheBookInstalled() =
        runTest {
            TafsirFixtures.create(storageDirectory, JALALAYN)
            TafsirFixtures.create(sourceDirectory, JALALAYN)
            val repository = backgroundScope.repository()
            repository.downloadedTafsirs(ayah)
            files.failDelete = true

            val failure = assertFailsWith<TafsirOperationException> { repository.delete(JALALAYN) }

            assertEquals(TafsirOperationException.Reason.Storage, failure.reason)
            assertEquals(TafsirDownloadState.Downloaded, repository.stateOf(JALALAYN))
            assertEquals(listOf(entry(JALALAYN)), repository.downloadedTafsirs(ayah).entries)

            files.failDelete = false
            repository.delete(JALALAYN)
            assertEquals(TafsirDownloadState.NotDownloaded, repository.stateOf(JALALAYN))
            assertFalse(installed(JALALAYN).exists())
        }

    @Test
    fun onDeviceEmitsOnInstallDamageAndDeletionButNotOnProgress() =
        runTest {
            TafsirFixtures.create(storageDirectory, JALALAYN)
            TafsirFixtures.create(sourceDirectory, MUQATIL)
            val repository = backgroundScope.repository()

            repository.onDevice.test {
                assertEquals(mapOf(JALALAYN to DOWNLOADED), awaitItem())

                repository.download(MUQATIL)
                assertEquals(mapOf(JALALAYN to DOWNLOADED, MUQATIL to DOWNLOADED), awaitItem())

                repository.delete(JALALAYN)
                assertEquals(mapOf(MUQATIL to DOWNLOADED), awaitItem())

                installed(MUQATIL).writeText("damaged")
                repository.downloadedTafsirs(ayah)
                assertEquals(mapOf(MUQATIL to TafsirDownloadState.Damaged), awaitItem())

                repository.delete(MUQATIL)
                assertEquals(emptyMap(), awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun anUnreadableBookDoesNotHideTheOthers() =
        runTest {
            listOf(JALALAYN, MUQATIL).forEach { TafsirFixtures.create(storageDirectory, it) }
            val repository = backgroundScope.repository()
            repository.downloadedTafsirs(ayah)

            // Damaged after the start-up check, before its first read.
            installed(MUQATIL).writeText("damaged")

            val texts = repository.downloadedTafsirs(ayah)
            assertEquals(listOf(entry(JALALAYN)), texts.entries)
            assertEquals(listOf(MUQATIL to true), texts.issues.map { it.book.slug to it.damaged })
            assertEquals(TafsirDownloadState.Damaged, repository.stateOf(MUQATIL))
            // Kept for the reader to replace or delete, not removed behind their back.
            assertTrue(installed(MUQATIL).exists())
        }

    @Test
    fun aReadThatFailsForNowIsReportedAndWorksAgainLater() =
        runTest {
            TafsirFixtures.create(storageDirectory, JALALAYN)
            val repository = backgroundScope.repository()
            // Found sound at start-up, then unreadable at its first read (an open connection would hide it).
            assertEquals(mapOf(JALALAYN to DOWNLOADED), repository.onDevice.first())
            val file = installed(JALALAYN)
            file.setReadable(false)
            // Running as root reads it anyway; then there is nothing to test.
            if (file.canRead()) return@runTest
            try {
                val texts = repository.downloadedTafsirs(ayah)

                assertEquals(listOf(JALALAYN to false), texts.issues.map { it.book.slug to it.damaged })
                assertEquals(TafsirDownloadState.Downloaded, repository.stateOf(JALALAYN))
                assertTrue(file.exists())
            } finally {
                file.setReadable(true)
            }

            // Nothing was installed or deleted in between: asking again is enough.
            assertEquals(DownloadedTafsirTexts(listOf(entry(JALALAYN))), repository.downloadedTafsirs(ayah))
        }

    @Test
    fun aSoundBookWithoutTextForTheAyahIsNotAFault() =
        runTest {
            TafsirFixtures.create(storageDirectory, JALALAYN, texts = mapOf(AyahKey(2, 1) to "elsewhere"))
            val repository = backgroundScope.repository()

            assertEquals(DownloadedTafsirTexts(emptyList()), repository.downloadedTafsirs(ayah))
            assertEquals(TafsirDownloadState.Downloaded, repository.stateOf(JALALAYN))
        }

    private companion object {
        const val JALALAYN = "jalalayn"
        const val MUQATIL = "muqatil"
        const val NASAFI = "nasafi"
        const val RAZI = "razi"
        val DOWNLOADED = TafsirDownloadState.Downloaded
    }
}
