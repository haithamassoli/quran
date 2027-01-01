package com.haithamassoli.aywabayan.data.pack

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class InstallingDataPackTest {
    private val fake = FakePack(bundledManifest = manifestJson(sampleDatabases), bundledDatabases = sampleDatabases)

    private fun TestScope.dataPack(store: DatabaseStore = fake) =
        InstallingDataPack(bundled = fake, store = store, scope = backgroundScope)

    /** Every state [pack] goes through from now on. */
    private fun TestScope.recordStates(
        pack: InstallingDataPack,
        of: StateFlow<DataPackState> = pack.state,
    ): List<DataPackState> {
        val states = mutableListOf<DataPackState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { of.collect { states += it } }
        return states
    }

    @Test
    fun freshInstallCopiesTheCoreDatabaseFirstAndReportsProgress() =
        runTest {
            val pack = dataPack()
            val states = recordStates(pack)
            val study = recordStates(pack, of = pack.study)

            pack.ensureInstalled()

            assertEquals(listOf(PackDatabase.CORE, PackDatabase.STUDY), fake.installs)
            sampleDatabases.forEach { (name, bytes) -> assertContentEquals(bytes, fake.installedDatabases[name]) }
            assertEquals(fake.bundledManifest, fake.installedManifestText)

            // Each tells its own copy, reported in two halves: the app waits for the first alone.
            val copied = listOf(0f, 0.5f, 1f).map(DataPackState::Installing)
            val whole = listOf(DataPackState.Checking) + copied + DataPackState.Ready
            assertEquals(whole, states)
            assertEquals(whole, study)
        }

    @Test
    fun theAppOpensWhileTheStudyDatabaseIsCopiedAndItsReadersWait() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            fake.installGate = gate
            fake.gated = PackDatabase.STUDY
            val pack = dataPack()

            assertEquals("/installed/quran-core.db", pack.databasePath(PackDatabase.CORE))
            val study = async { pack.databasePath(PackDatabase.STUDY) }
            runCurrent()

            assertEquals(DataPackState.Ready, pack.state.value)
            assertEquals(DataPackState.Installing(0f), pack.study.value)
            assertFalse(study.isCompleted)

            gate.complete(Unit)
            assertEquals("/installed/quran-study.db", study.await())
            assertEquals(DataPackState.Ready, pack.study.value)
            assertEquals(1, fake.installs.count { it == PackDatabase.STUDY })
        }

    /** A full disk: the reader stays in the app, and only the retry copies again, not each text they ask for. */
    @Test
    fun aFailedStudyCopyKeepsTheAppOpenAndItsReadersWaitForTheRetry() =
        runTest {
            fake.failOn = PackDatabase.STUDY
            val pack = dataPack()
            val states = recordStates(pack)

            pack.ensureInstalled()
            val waiting = List(2) { async { pack.databasePath(PackDatabase.STUDY) } }
            runCurrent()

            assertEquals(DataPackState.Failed("No space left on device"), pack.study.value)
            assertEquals("/installed/quran-core.db", pack.databasePath(PackDatabase.CORE))
            assertTrue(waiting.none { it.isCompleted })
            assertEquals(listOf(PackDatabase.CORE, PackDatabase.STUDY), fake.installs)

            // Still no room, then there is.
            pack.ensureInstalled()
            runCurrent()
            assertTrue(waiting.none { it.isCompleted })
            fake.failOn = null
            pack.ensureInstalled()

            assertEquals(List(2) { "/installed/quran-study.db" }, waiting.awaitAll())
            assertEquals(1, fake.installs.count { it == PackDatabase.CORE })
            assertEquals(fake.bundledManifest, fake.installedManifestText)
            // Open from the first copy on, whatever became of the other.
            assertEquals(DataPackState.Ready, states.last())
            assertEquals(1, states.count { it == DataPackState.Ready })
        }

    /** Each process ends in the copy of the study database, which the next one begins again without the finished one. */
    @Test
    fun aFinishedDatabaseIsNotCopiedAgainAfterTheProcessEnded() =
        runTest {
            fake.installGate = CompletableDeferred()
            fake.gated = PackDatabase.STUDY
            repeat(3) {
                val process = CoroutineScope(coroutineContext + Job())
                val pack = InstallingDataPack(bundled = fake, store = fake, scope = process)
                assertEquals("/installed/quran-core.db", pack.databasePath(PackDatabase.CORE))
                runCurrent()
                process.cancel()
                runCurrent()
            }
            assertEquals(listOf(PackDatabase.CORE), fake.installs)

            fake.installGate = null
            dataPack().ensureInstalled()
            assertEquals(listOf(PackDatabase.CORE, PackDatabase.STUDY), fake.installs)
            assertEquals(fake.bundledManifest, fake.installedManifestText)
        }

    /** The start of a process, which may be there for a widget alone, looks for the pack this way. */
    @Test
    fun aLookFindsThePackInPlaceAndCopiesNothingWhereItIsNot() =
        runTest {
            val pack = dataPack()
            pack.look()
            assertEquals(DataPackState.Checking, pack.state.value)
            assertTrue(fake.installs.isEmpty())

            pack.ensureInstalled()
            assertEquals(DataPackState.Ready, pack.state.value)

            val next = dataPack()
            next.look()
            assertEquals(DataPackState.Ready, next.state.value)
        }

    @Test
    fun aLookThatFailsLeavesTheReasonToTheInstall() =
        runTest {
            fake.bundledManifest = "{"
            val pack = dataPack()

            pack.look()
            assertEquals(DataPackState.Checking, pack.state.value)

            pack.ensureInstalled()
            assertIs<DataPackState.Failed>(pack.state.value)
        }

    @Test
    fun anUpToDateInstallIsReadyWithoutCopying() =
        runTest {
            fake.markInstalled()
            val pack = dataPack()
            val states = recordStates(pack)

            pack.ensureInstalled()

            assertEquals(emptyList(), fake.installs)
            assertEquals(listOf(DataPackState.Checking, DataPackState.Ready), states)
            assertEquals("/installed/quran-core.db", pack.databasePath(PackDatabase.CORE))
        }

    @Test
    fun aChangedHashReinstallsOnlyThatDatabase() =
        runTest {
            fake.markInstalled()
            fake.installedManifestText =
                fake.bundledManifest!!.replace("v1-quran-study.db", "old-quran-study.db")

            dataPack().ensureInstalled()

            assertEquals(listOf(PackDatabase.STUDY), fake.installs)
            assertEquals(fake.bundledManifest, fake.installedManifestText)
        }

    /** An update: what is open then is of this version, each database on its own. */
    @Test
    fun anUpdateHandsOutNoDatabaseOfTheVersionBefore() =
        runTest {
            for (changed in PackDatabase.entries) {
                fake.markInstalled()
                fake.installedManifestText =
                    fake.bundledManifest!!.replace("v1-${changed.fileName}", "old-${changed.fileName}")
                val gate = CompletableDeferred<Unit>()
                fake.installGate = gate
                val pack = dataPack()

                val paths = PackDatabase.entries.associateWith { file -> async { pack.databasePath(file) } }
                runCurrent()

                paths.forEach { (file, path) -> assertEquals(file != changed, path.isCompleted, "$file of $changed") }
                assertFalse(changed.fileName in fake.installedDatabases, "the old copy makes room first")
                gate.complete(Unit)
                paths.values.awaitAll()
            }
        }

    @Test
    fun theStaleDatabasesAreDeletedBeforeAnyCopyAndTheOthersAreKept() =
        runTest {
            fake.markInstalled()
            fake.installedManifestText =
                fake.bundledManifest!!.replace("v1-quran-study.db", "old-quran-study.db")
            fake.failOn = PackDatabase.STUDY

            dataPack().ensureInstalled()

            assertEquals(listOf(listOf(PackDatabase.STUDY)), fake.discarded)
            // A failed update leaves no stale copy behind, only the database that was still current.
            assertEquals(setOf(PackDatabase.CORE.fileName), fake.installedDatabases.keys)
        }

    @Test
    fun anotherInstalledSchemaVersionReinstallsEverything() =
        runTest {
            fake.markInstalled()
            fake.installedManifestText = manifestJson(sampleDatabases, schemaVersion = 0)

            dataPack().ensureInstalled()

            assertEquals(listOf(PackDatabase.CORE, PackDatabase.STUDY), fake.installs)
        }

    @Test
    fun aTruncatedInstalledDatabaseIsCopiedAgain() =
        runTest {
            fake.markInstalled()
            fake.installedDatabases[PackDatabase.CORE.fileName] = ByteArray(10)

            dataPack().ensureInstalled()

            assertEquals(listOf(PackDatabase.CORE), fake.installs)
        }

    @Test
    fun anUnreadableInstalledManifestReinstallsEverything() =
        runTest {
            fake.markInstalled()
            fake.installedManifestText = "{not json"

            val pack = dataPack()
            pack.ensureInstalled()

            assertEquals(listOf(PackDatabase.CORE, PackDatabase.STUDY), fake.installs)
            assertEquals(DataPackState.Ready, pack.state.value)
        }

    @Test
    fun anAppWithoutAPackReportsMissingAndOpensNoDatabase() =
        runTest {
            fake.bundledManifest = null
            val pack = dataPack()

            pack.ensureInstalled()

            assertEquals(DataPackState.Missing, pack.state.value)
            assertEquals(emptyList(), fake.installs)
            assertEquals(DataPackState.Missing, pack.study.value)
            PackDatabase.entries.forEach { assertFailsWith<IllegalStateException> { pack.databasePath(it) } }
        }

    @Test
    fun aFailedCopyOfTheCoreDatabaseReportsFailedLeavesNoManifestAndIsRetried() =
        runTest {
            fake.markInstalled()
            fake.installedManifestText = manifestJson(sampleDatabases, hashSeed = "old")
            fake.failOn = PackDatabase.CORE
            val pack = dataPack()

            pack.ensureInstalled()

            assertEquals(DataPackState.Failed("No space left on device"), pack.state.value)
            // The old manifest is gone, so the half-updated databases are never taken for a complete install.
            assertNull(fake.installedManifestText)
            PackDatabase.entries.forEach { assertFailsWith<IllegalStateException> { pack.databasePath(it) } }

            fake.failOn = null
            pack.ensureInstalled()

            assertEquals(DataPackState.Ready, pack.state.value)
            assertEquals(fake.bundledManifest, fake.installedManifestText)
        }

    @Test
    fun aCopyOfTheWrongSizeFails() =
        runTest {
            fake.bundledManifest =
                manifestJson(sampleDatabases).replace(""""bytes":300""", """"bytes":301""")
            val pack = dataPack()

            pack.ensureInstalled()

            val state = assertIs<DataPackState.Failed>(pack.state.value)
            assertTrue("quran-core.db" in state.message, state.message)
            assertNull(fake.installedManifestText)
        }

    @Test
    fun aPackOfAnotherSchemaVersionFails() =
        runTest {
            fake.bundledManifest = manifestJson(sampleDatabases, schemaVersion = SUPPORTED_SCHEMA_VERSION + 1)
            val pack = dataPack()

            pack.ensureInstalled()

            assertIs<DataPackState.Failed>(pack.state.value)
            assertEquals(emptyList(), fake.installs)
        }

    @Test
    fun aMalformedOrIncompleteManifestFails() =
        runTest {
            fake.bundledManifest = "[]"
            val pack = dataPack()
            pack.ensureInstalled()
            assertIs<DataPackState.Failed>(pack.state.value)

            fake.bundledManifest = manifestJson(mapOf(PackDatabase.CORE.fileName to ByteArray(1)))
            pack.ensureInstalled()
            val state = assertIs<DataPackState.Failed>(pack.state.value)
            assertTrue("quran-study.db" in state.message, state.message)
        }

    @Test
    fun concurrentCallersShareOneInstall() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            fake.installGate = gate
            val pack = dataPack()

            val callers = List(3) { async { pack.ensureInstalled() } }
            runCurrent()
            assertEquals(DataPackState.Installing(0f), pack.state.value)
            gate.complete(Unit)
            callers.awaitAll()

            assertEquals(listOf(PackDatabase.CORE, PackDatabase.STUDY), fake.installs)
            assertEquals(DataPackState.Ready, pack.state.value)
        }

    @Test
    fun aCallerQueuedDuringAnImmediateInstallDoesNotRestartIt() =
        runTest {
            lateinit var pack: InstallingDataPack
            val bundled =
                object : BundledPack {
                    override suspend fun read(path: String): ByteArray? {
                        // Queue the second caller while the first still holds the lock and has yet to publish Ready.
                        if (fake.reads.isEmpty()) launch(start = CoroutineStart.UNDISPATCHED) { pack.ensureInstalled() }
                        return fake.read(path)
                    }
                }
            pack = InstallingDataPack(bundled, fake, backgroundScope + UnconfinedTestDispatcher(testScheduler))

            pack.ensureInstalled()
            runCurrent()

            assertEquals(DataPackState.Ready, pack.state.value)
            assertEquals(listOf(MANIFEST_FILE_NAME), fake.reads)
        }

    @Test
    fun aReadyPackIsNotCheckedAgain() =
        runTest {
            val pack = dataPack()
            pack.ensureInstalled()
            val manifestReads = fake.reads.count { it == MANIFEST_FILE_NAME }

            pack.ensureInstalled()
            pack.databasePath(PackDatabase.STUDY)

            assertEquals(manifestReads, fake.reads.count { it == MANIFEST_FILE_NAME })
        }

    @Test
    fun anInPlaceStoreThatMatchesTheManifestIsReady() =
        runTest {
            val pack = dataPack(store = InPlaceStore(fake.bundledManifest, sampleDatabases))

            pack.ensureInstalled()

            assertEquals(DataPackState.Ready, pack.state.value)
            assertEquals("/bundle/quran-study.db", pack.databasePath(PackDatabase.STUDY))
        }

    @Test
    fun anInPlaceStoreThatDoesNotMatchTheManifestFails() =
        runTest {
            val pack =
                dataPack(store = InPlaceStore(fake.bundledManifest, sampleDatabases - PackDatabase.STUDY.fileName))

            pack.ensureInstalled()

            // Nothing is copied there, so nothing would ever bring the other one.
            assertIs<DataPackState.Failed>(pack.state.value)
        }

    /** A bundle that SQLite opens in place, like the iOS app bundle. */
    private class InPlaceStore(
        private val manifest: String?,
        private val databases: Map<String, ByteArray>,
    ) : DatabaseStore {
        override fun path(file: PackDatabase): String = "/bundle/${file.fileName}"

        override suspend fun installedManifest(): String? = manifest

        override suspend fun installedSize(file: PackDatabase): Long? = databases[file.fileName]?.size?.toLong()
    }
}
