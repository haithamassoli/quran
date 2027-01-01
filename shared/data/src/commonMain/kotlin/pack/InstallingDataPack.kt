package com.haithamassoli.aywabayan.data.pack

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
 * The work runs in [scope], not in the caller, so it survives the cancellation of the screen that started it,
 * and concurrent callers await the same run.
 */
internal class InstallingDataPack(
    private val bundled: BundledPack,
    private val store: DatabaseStore,
    private val scope: CoroutineScope,
) : DataPack {
    private val mutableState = MutableStateFlow<DataPackState>(DataPackState.Checking)
    override val state: StateFlow<DataPackState> = mutableState.asStateFlow()

    private val runLock = Mutex()
    private var run: Deferred<Unit>? = null
    private var looked: Deferred<Unit>? = null

    override suspend fun look() {
        val current =
            runLock.withLock {
                if (mutableState.value != DataPackState.Checking) return
                looked
                    ?: scope.async { if (isInstalled()) mutableState.value = DataPackState.Ready }.also { looked = it }
            }
        current.await()
    }

    override suspend fun ensureInstalled() {
        // The look the process began with. It mostly finds the databases in place, and then this is all there is to do.
        runLock.withLock { looked }?.await()
        val current =
            runLock.withLock {
                // An earlier caller may have finished the install while this caller waited for the lock.
                if (mutableState.value == DataPackState.Ready) return
                run?.takeIf { it.isActive } ?: scope.async { check() }.also { run = it }
            }
        current.await()
    }

    /**
     * Absolute path of database [file], available once the pack is [DataPackState.Ready]. Repositories open
     * their connections through this, so they never see a database that is missing or still being copied.
     *
     * @throws IllegalStateException when the pack is missing or failed to install.
     */
    suspend fun databasePath(file: PackDatabase): String {
        ensureInstalled()
        val current = mutableState.value
        check(current == DataPackState.Ready) { "The data pack is not available: $current" }
        return store.path(file)
    }

    /** `false` also when it cannot be told, which [check] then finds the reason of. */
    private suspend fun isInstalled(): Boolean =
        try {
            val manifest = bundled.read(MANIFEST_FILE_NAME)?.decodeToString()?.let(PackManifest::parse)
            manifest?.schemaVersion == SUPPORTED_SCHEMA_VERSION && staleDatabases(manifest).isEmpty()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }

    private suspend fun check() {
        mutableState.value = DataPackState.Checking
        mutableState.value =
            try {
                installIfNeeded()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DataPackState.Failed(e.message ?: e::class.simpleName.orEmpty())
            }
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
        copy(stale, manifest, writableStore)
        writableStore.commit(manifestText)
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
        writableStore: WritableDatabaseStore,
    ) {
        val totalBytes = files.sumOf { manifest.entry(it).bytes }.coerceAtLeast(1)
        var doneBytes = 0L
        mutableState.value = DataPackState.Installing(progress = 0f)
        writableStore.beginInstall(stale = files)
        for (file in files) {
            val expectedBytes = manifest.entry(file).bytes
            val copiedBytes =
                writableStore.install(file) { bytes ->
                    val progress = (doneBytes + bytes).toFloat() / totalBytes
                    mutableState.value = DataPackState.Installing(progress.coerceIn(0f, 1f))
                }
            if (copiedBytes != expectedBytes) {
                throw PackException("${file.fileName}: copied $copiedBytes bytes, the manifest lists $expectedBytes")
            }
            doneBytes += copiedBytes
        }
    }
}
