package io.github.haithamassoli44.quran.data.pack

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
            store.beginInstall(stale = listOf(PackDatabase.CORE))
            val progress = mutableListOf<Long>()

            val copied = store.install(PackDatabase.CORE) { progress += it }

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
            store.beginInstall(stale = listOf(PackDatabase.CORE))
            assertNull(store.installedManifest())

            store.commit("""{"schema_version":1}""")
            assertEquals("""{"schema_version":1}""", store.installedManifest())

            store.beginInstall(stale = listOf(PackDatabase.CORE))
            assertNull(store.installedManifest())
        }

    @Test
    fun aFailedCopyKeepsThePreviousFileAndLeavesNoTemporaryFile() =
        runTest {
            store.beginInstall(stale = listOf(PackDatabase.CORE))
            store.install(PackDatabase.CORE) {}
            bundled = { failingAfter(bytes = 300_000) }

            assertFailsWith<IOException> { store.install(PackDatabase.CORE) {} }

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

            store.beginInstall(stale = listOf(PackDatabase.CORE))

            assertNull(store.installedManifest())
            assertNull(store.installedSize(PackDatabase.CORE))
            assertEquals(10L, store.installedSize(PackDatabase.STUDY))
            assertEquals(listOf(PackDatabase.STUDY.fileName), directory.list()?.toList())
        }

    @Test
    fun aMissingDatabaseHasNoSize() =
        runTest {
            assertNull(store.installedSize(PackDatabase.STUDY))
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
