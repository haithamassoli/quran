package com.haithamassoli.aywabayan.data.study

import com.haithamassoli.aywabayan.core.AyahKey
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import java.io.File
import java.util.concurrent.CountDownLatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** The per-book lock of [DownloadedTafsirStorage] against deletion and replacement, on real files and SQLite. */
class DownloadedTafsirStorageTest {
    private val directory = TafsirFixtures.directory()
    private val files = platformTafsirFiles()
    private val storage = DownloadedTafsirStorage({ directory.path }, files)
    private val ayah = AyahKey(1, 1)

    @Test
    fun aDeletionWaitsForTheReadInProgress() =
        runTest {
            TafsirFixtures.create(directory, SLUG, texts = mapOf(ayah to "text"))
            val reading = CompletableDeferred<Unit>()
            val finishRead = CountDownLatch(1)
            val deletionStarted = CompletableDeferred<Unit>()

            val read =
                async(Dispatchers.IO) {
                    storage.read(SLUG) { connection ->
                        reading.complete(Unit)
                        finishRead.await()
                        connection.loadDownloadedTafsirText(ayah)
                    }
                }
            reading.await()
            val deletion =
                async(Dispatchers.IO) {
                    storage.exclusive(SLUG) { path ->
                        deletionStarted.complete(Unit)
                        files.delete(path)
                    }
                }

            assertFalse(deletionStarted.isCompleted)
            finishRead.countDown()

            // Before the per-book lock, the deletion could close the connection under this read.
            assertEquals("text", read.await())
            deletion.await()
            assertFailsWith<TafsirFileException> { storage.read(SLUG) { it.loadDownloadedTafsirText(ayah) } }
        }

    @Test
    fun aBookWithoutAnEntryForTheAyahReadsAsNull() =
        runTest {
            TafsirFixtures.create(directory, SLUG, texts = mapOf(AyahKey(2, 1) to "other"))

            assertNull(storage.read(SLUG) { it.loadDownloadedTafsirText(ayah) })
        }

    @Test
    fun aReplacedBookIsReadFromTheNewFile() =
        runTest {
            TafsirFixtures.create(directory, SLUG, texts = mapOf(ayah to "old"))
            assertEquals("old", storage.read(SLUG) { it.loadDownloadedTafsirText(ayah) })

            val replacement = TafsirFixtures.create(directory, SLUG, texts = mapOf(ayah to "new"), fileName = "next")
            storage.exclusive(SLUG) { path -> files.replace(replacement.path, path) }

            // A cached connection would still read the old, unlinked file.
            assertEquals("new", storage.read(SLUG) { it.loadDownloadedTafsirText(ayah) })
        }

    @Test
    fun aBookNotOnDiskIsReportedMissingWithoutCreatingAFile() =
        runTest {
            assertFailsWith<TafsirFileException> { storage.read(SLUG) { it.loadDownloadedTafsirText(ayah) } }
            assertFalse(File(directory, "$SLUG.db").exists())
        }

    private companion object {
        const val SLUG = "jalalayn"
    }
}
