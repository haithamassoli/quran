package com.haithamassoli.aywabayan.data.pack

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The [DataPack] state machine, the same on every platform:
 *
 * `Checking` → `Ready` when the [store] already holds the databases listed in the bundled manifest (always the
 * case on iOS and the JVM, where the store is the bundle itself), `Checking` → `Installing(progress)` → `Ready`
 * when they have to be copied first (Android, first start or after an app update with a new pack), `Missing`
 * when the app ships without a pack, and `Failed` on any error. A failed or missing pack is checked again on
 * the next [ensureInstalled].
 *
 * There is one such state for each database: [state] for the one the app opens with, [study] for the other. They go
 * the same way together, except where the databases are copied: there [state] is `Ready` as soon as its own is in
 * place, and is not taken back when the copy of the other fails.
 *
 * The work runs in [scope], not in the caller, so it survives the cancellation of the screen that started it,
 * and concurrent callers await the same run.
 */
internal class InstallingDataPack(
    private val bundled: BundledPack,
    private val store: DatabaseStore,
    private val scope: CoroutineScope,
) : DataPack {
    private val states = DatabaseStates()
    override val state: StateFlow<DataPackState> = states.core.asStateFlow()
    override val study: StateFlow<DataPackState> = states.study.asStateFlow()

    private val runLock = Mutex()
    private var run: Deferred<Unit>? = null
    private var looked: Deferred<Unit>? = null

    override suspend fun look() {
        val current =
            runLock.withLock {
                if (state.value != DataPackState.Checking) return
                looked ?: scope.async { if (isInstalled()) states.settle(DataPackState.Ready) }.also { looked = it }
            }
        current.await()
    }

    override suspend fun ensureInstalled() {
        install()?.await()
    }

    /** The install that is running, or a new one; `null` when everything is in place. */
    private suspend fun install(): Deferred<Unit>? {
        // The look the process began with. It mostly finds the databases in place, and then this is all there is to do.
        runLock.withLock { looked }?.await()
        return runLock.withLock {
            val waiting = states.notReady()
            val running = run?.takeIf { it.isActive }
            when {
                // An earlier caller may have finished the install while this caller waited for the lock.
                waiting.isEmpty() -> {
                    null
                }

                running != null -> {
                    running
                }

                else -> {
                    // Before the work starts: who waits for its outcome must not take the last one for it.
                    waiting.forEach { it.value = DataPackState.Checking }
                    scope.async { states.settle(outcome()) }.also { run = it }
                }
            }
        }
    }

    /**
     * Absolute path of database [file], available once that one is [DataPackState.Ready]. Repositories open
     * their connections through this, so they never see a database that is missing or still being copied.
     *
     * While the app is open and only the copy of [PackDatabase.STUDY] failed, this waits until the reader has asked for
     * another attempt ([ensureInstalled]) and it went well. The screens then fill by themselves, and the texts asked for
     * meanwhile do not each fill the disk again.
     *
     * @throws IllegalStateException when the pack is missing or failed to install.
     */
    suspend fun databasePath(file: PackDatabase): String {
        when (file) {
            PackDatabase.CORE -> awaitCore()
            PackDatabase.STUDY -> awaitStudy()
        }
        return store.path(file)
    }

    private suspend fun awaitCore() {
        if (state.value == DataPackState.Ready) return
        install()
        val settled = state.first { it.settled }
        check(settled == DataPackState.Ready) { "The data pack is not available: $settled" }
    }

    private suspend fun awaitStudy() {
        while (study.value != DataPackState.Ready) {
            if (state.value == DataPackState.Ready) study.first { it == DataPackState.Ready || !it.settled }
            install()
            if (study.first { it.settled } == DataPackState.Ready) return
            val app = state.first { it.settled }
            check(app == DataPackState.Ready) { "The data pack is not available: $app" }
        }
    }

    /** `false` also when it cannot be told, which [outcome] then finds the reason of. */
    private suspend fun isInstalled(): Boolean =
        try {
            val manifest = bundled.read(MANIFEST_FILE_NAME)?.decodeToString()?.let(PackManifest::parse)
            manifest?.schemaVersion == SUPPORTED_SCHEMA_VERSION && staleDatabases(manifest).isEmpty()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }

    private suspend fun outcome(): DataPackState =
        try {
            installIfNeeded()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DataPackState.Failed(e.message ?: e::class.simpleName.orEmpty())
        }

    private suspend fun installIfNeeded(): DataPackState {
        val manifestText = bundled.read(MANIFEST_FILE_NAME)?.decodeToString() ?: return DataPackState.Missing
        val manifest = PackManifest.parse(manifestText)
        if (manifest.schemaVersion != SUPPORTED_SCHEMA_VERSION) {
            throw PackException(
                "The data pack has schema version ${manifest.schemaVersion}; this app reads $SUPPORTED_SCHEMA_VERSION",
            )
        }
        val stale = staleDatabases(manifest)
        if (stale.isEmpty()) return DataPackState.Ready

        val writableStore =
            store as? WritableDatabaseStore
                ?: throw PackException("The bundled databases do not match $MANIFEST_FILE_NAME")
        copy(stale, manifest, manifestText, writableStore)
        return DataPackState.Ready
    }

    /** The databases whose installed copy is absent, of another size, or listed with another hash or schema. */
    private suspend fun staleDatabases(bundled: PackManifest): List<PackDatabase> {
        // An unreadable installed manifest is treated like no manifest: everything is copied again.
        val installed = store.installedManifest()?.let { runCatching { PackManifest.parse(it) }.getOrNull() }
        return PackDatabase.entries.filter { file ->
            val wanted = bundled.entry(file)
            installed == null ||
                installed.schemaVersion != bundled.schemaVersion ||
                installed.files[file.fileName] != wanted ||
                store.installedSize(file) != wanted.bytes
        }
    }

    private suspend fun copy(
        files: List<PackDatabase>,
        manifest: PackManifest,
        manifestText: String,
        writableStore: WritableDatabaseStore,
    ) {
        val inPlace = (PackDatabase.entries - files.toSet()).toMutableList()
        inPlace.forEach { states.of(it).value = DataPackState.Ready }
        files.forEach { states.of(it).value = DataPackState.Installing(progress = 0f) }
        writableStore.beginInstall(stale = files, kept = if (inPlace.isEmpty()) null else manifest.of(inPlace))
        for (file in files) {
            val state = states.of(file)
            val expectedBytes = manifest.entry(file).bytes
            val copiedBytes =
                writableStore.install(file, expectedBytes) { bytes ->
                    val progress = bytes.toFloat() / expectedBytes.coerceAtLeast(1)
                    state.value = DataPackState.Installing(progress.coerceIn(0f, 1f))
                }
            if (copiedBytes != expectedBytes) {
                throw PackException("${file.fileName}: copied $copiedBytes bytes, the manifest lists $expectedBytes")
            }
            inPlace += file
            // Recorded one by one: a process that ends in the next copy does not copy this one again.
            val whole = inPlace.containsAll(PackDatabase.entries)
            writableStore.commit(if (whole) manifestText else manifest.of(inPlace))
            state.value = DataPackState.Ready
        }
    }
}

/** The state of each database, in [InstallingDataPack]. */
private class DatabaseStates {
    val core = MutableStateFlow<DataPackState>(DataPackState.Checking)
    val study = MutableStateFlow<DataPackState>(DataPackState.Checking)

    fun of(file: PackDatabase) =
        when (file) {
            PackDatabase.CORE -> core
            PackDatabase.STUDY -> study
        }

    /** The app's last: whoever sees it `Ready` finds the other one told as well, when both are in place. */
    fun notReady() = listOf(study, core).filter { it.value != DataPackState.Ready }

    /** Gives [outcome] to the databases that are not in place: one that is stays so, and the reader in the app. */
    fun settle(outcome: DataPackState) = notReady().forEach { it.value = outcome }
}
