package com.haithamassoli.aywabayan.data.pack

import kotlinx.coroutines.test.runTest
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FileDatabaseStoreTest {
    private val root = createTempDirectory("quran-store").toFile()
    private val directory = File(root, "quran-data")
    private val core = ByteArray(600_000) { (it % 251).toByte() }
    private var bundled: (String) -> InputStream = { name ->
        check(name == PackDatabase.CORE.fileName) { "unexpected $name" }
        ByteArrayInputStream(core)
    }
    private val store = FileDatabaseStore(directory) { bundled(it) }

    @AfterTest
    fun deleteFiles() {
        root.deleteRecursively()
    }

    @Test
    fun installStreamsTheBundledFileWithProgress() =
        runTest {
            store.beginInstall(stale = listOf(PackDatabase.CORE), kept = null)
            val progress = mutableListOf<Long>()

            val copied = store.install(PackDatabase.CORE, core.size.toLong()) { progress += it }

            assertEquals(core.size.toLong(), copied)
            assertContentEquals(core, File(store.path(PackDatabase.CORE)).readBytes())
            assertEquals(core.size.toLong(), store.installedSize(PackDatabase.CORE))
            assertEquals(core.size.toLong(), progress.last())
            assertEquals(progress.sorted(), progress)
            assertTrue(progress.size > 1, "copied in chunks")
            assertEquals(listOf(PackDatabase.CORE.fileName), directory.list()?.toList())
        }

    @Test
    fun commitStoresTheManifestAndBeginInstallForgetsIt() =
        runTest {
            store.beginInstall(stale = listOf(PackDatabase.CORE), kept = null)
            assertNull(store.installedManifest())

            store.commit("""{"schema_version":1}""")
            assertEquals("""{"schema_version":1}""", store.installedManifest())

            store.beginInstall(stale = listOf(PackDatabase.CORE), kept = null)
            assertNull(store.installedManifest())
        }

    @Test
    fun aFailedCopyKeepsThePreviousFileAndLeavesNoTemporaryFile() =
        runTest {
            store.beginInstall(stale = listOf(PackDatabase.CORE), kept = null)
            store.install(PackDatabase.CORE, core.size.toLong()) {}
            bundled = { failingAfter(bytes = 300_000) }

            assertFailsWith<IOException> { store.install(PackDatabase.CORE, core.size.toLong()) {} }

            assertContentEquals(core, File(store.path(PackDatabase.CORE)).readBytes())
            assertEquals(listOf(PackDatabase.CORE.fileName), directory.list()?.toList())
        }

    @Test
    fun beginInstallDeletesOnlyTheStaleDatabasesAndLeftoverTemporaryFiles() =
        runTest {
            directory.mkdirs()
            File(directory, PackDatabase.CORE.fileName).writeBytes(core)
            File(directory, "${PackDatabase.CORE.fileName}.tmp").writeBytes(core)
            File(directory, PackDatabase.STUDY.fileName).writeBytes(ByteArray(10))
            store.commit("""{"schema_version":1}""")

            store.beginInstall(stale = listOf(PackDatabase.CORE), kept = null)

            assertNull(store.installedManifest())
            assertNull(store.installedSize(PackDatabase.CORE))
            assertEquals(10L, store.installedSize(PackDatabase.STUDY))
            assertEquals(listOf(PackDatabase.STUDY.fileName), directory.list()?.toList())
        }

    /** What stays is on record all along, so a process that ends in the copy does not copy it again. */
    @Test
    fun beginInstallLeavesTheManifestOfWhatStays() =
        runTest {
            store.beginInstall(stale = PackDatabase.entries, kept = null)
            store.commit("""{"schema_version":1}""")

            store.beginInstall(stale = listOf(PackDatabase.STUDY), kept = """{"schema_version":2}""")

            assertEquals("""{"schema_version":2}""", store.installedManifest())
        }

    /** The reader may be in the app: a copy that cannot fit must not take the last room from their bookmarks. */
    @Test
    fun aCopyThatDoesNotFitWritesNothing() =
        runTest {
            var free = core.size - 1L
            var opened = 0
            bundled = { ByteArrayInputStream(core).also { opened++ } }
            val full = FileDatabaseStore(directory, freeBytes = { free }) { bundled(it) }
            full.beginInstall(stale = listOf(PackDatabase.CORE), kept = null)

            assertFailsWith<PackException> { full.install(PackDatabase.CORE, core.size.toLong()) {} }
            assertEquals(0, opened)

            // A disk that does not tell is tried.
            free = 0
            assertEquals(core.size.toLong(), full.install(PackDatabase.CORE, core.size.toLong()) {})
        }

    /** A stream that delivers [bytes] bytes and then fails, like a read error in the middle of a copy. */
    private fun failingAfter(bytes: Int): InputStream =
        object : InputStream() {
            private var remaining = bytes

            override fun read(): Int {
                if (remaining-- <= 0) throw IOException("read error")
                return 0
            }
        }
}
