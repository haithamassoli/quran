package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.SQLiteException
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import com.haithamassoli.aywabayan.data.sqlite.ReadOnlyDatabase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

private typealias CatalogStates = List<Pair<DownloadableTafsir, TafsirDownloadState>>

/**
 * [DownloadedTafsirRepository] over [DownloadedTafsirStorage]; installing a book copies its database from
 * [source] into the storage.
 *
 * - **Start-up.** The storage folder is scanned once, in the background from construction on. Every query and
 *   change waits for that scan, so none of them sees the placeholder states, and the scan cannot overwrite a
 *   change made after it. A failed scan is retried by the next call that needs it.
 * - **Installing.** A request claims its book (as [TafsirDownloadState.Queued]) before it waits for its turn, so
 *   repeated taps start one copy. The copy goes to `<slug>.db.tmp`, is checked ([downloadedTafsirProblem]), and
 *   only then renamed over `<slug>.db`; a failure or cancellation before that rename removes only the temporary
 *   file, and the rename and the [TafsirDownloadState.Downloaded] state that follows it cannot be cancelled
 *   halfway.
 * - **Reading and deleting** go through the per-book lock of [DownloadedTafsirStorage], so a deletion never
 *   closes a connection in use, and a reader never opens a file that is being replaced.
 */
internal class DefaultDownloadedTafsirRepository(
    private val storage: DownloadedTafsirStorage,
    private val source: TafsirSource,
    private val files: TafsirFiles,
    scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : DownloadedTafsirRepository {
    private val states: MutableStateFlow<CatalogStates> =
        MutableStateFlow(DownloadableTafsirs.all.map { it to TafsirDownloadState.NotDownloaded })
    override val tafsirs: StateFlow<CatalogStates> = states.asStateFlow()

    /** True once the scan has published the state of every book; never false again. */
    private val scanned = MutableStateFlow(false)
    private val scanLock = Mutex()

    // One copy at a time: progress stays meaningful, and two large copies do not compete for the disk.
    private val copyLock = Mutex()

    override val installed: Flow<Set<String>> =
        combine(scanned, states) { done, list -> if (done) list.installedSlugs() else null }
            .filterNotNull()
            .distinctUntilChanged()
            // Without a scan there is nothing to report; say so rather than staying silent.
            .onStart { if (!tryScan()) emit(emptySet()) }

    init {
        scope.launch { tryScan() }
    }

    override suspend fun download(slug: String) {
        requireNotNull(DownloadableTafsirs.find(slug)) { "$slug is not in the catalog" }
        ensureScanned()
        if (!claim(slug)) return
        try {
            copyLock.withLock { install(slug) }
        } catch (e: TafsirFileException) {
            throw TafsirOperationException(TafsirOperationException.Reason.Storage, e.message.orEmpty(), e)
        } finally {
            // Only the commit in [install] sets Downloaded; any other way out returns the book to where it was.
            if (states.value.stateOf(slug) != TafsirDownloadState.Downloaded) {
                withContext(NonCancellable + io) {
                    deleteQuietly(temporaryPathOf(slug))
                    setState(slug, TafsirDownloadState.NotDownloaded)
                }
            }
        }
    }

    override suspend fun delete(slug: String) {
        requireNotNull(DownloadableTafsirs.find(slug)) { "$slug is not in the catalog" }
        ensureScanned()
        if (states.value.stateOf(slug) != TafsirDownloadState.Downloaded) return
        try {
            storage.exclusive(slug) { path ->
                // Checked again under the lock: a second delete may have finished while this one waited.
                if (states.value.stateOf(slug) != TafsirDownloadState.Downloaded) return@exclusive
                withContext(NonCancellable + io) {
                    files.delete(path)
                    setState(slug, notInstalledState(slug))
                }
            }
        } catch (e: TafsirFileException) {
            throw TafsirOperationException(TafsirOperationException.Reason.Storage, e.message.orEmpty(), e)
        }
    }

    override suspend fun downloadedTafsirs(key: AyahKey): List<TafsirEntry> {
        ensureScanned()
        return states.value
            .filter { it.second == TafsirDownloadState.Downloaded }
            .mapNotNull { (tafsir, _) ->
                // One unreadable book must not hide the others; it is left out and can be reinstalled.
                val text =
                    try {
                        storage.read(tafsir.slug) { it.loadDownloadedTafsirText(key) }
                    } catch (_: SQLiteException) {
                        null
                    }
                text?.let { TafsirEntry(book = tafsir.toBook(), text = it) }
            }
    }

    /** Copies, checks and commits [slug]; the caller holds [copyLock] and has claimed the book. */
    private suspend fun install(slug: String) {
        setState(slug, TafsirDownloadState.Downloading(0f))
        val path = storage.pathFor(slug)
        val temporary = temporaryPathOf(slug)
        withContext(io) {
            files.createDirectories(storage.directory())
            var percent = 0
            source.copyTo(slug, temporary) { progress ->
                // Whole percents are enough for the screen and spare it one update per chunk.
                val now = (progress * PERCENT).toInt()
                if (now != percent) {
                    percent = now
                    setState(slug, TafsirDownloadState.Downloading(now / PERCENT.toFloat()))
                }
            }
            problemWith(temporary, slug, thorough = true)?.let { problem ->
                throw TafsirOperationException(TafsirOperationException.Reason.InvalidFile, "$slug: $problem")
            }
        }
        // The last point where cancelling leaves the previous file and state as they were.
        currentCoroutineContext().ensureActive()
        withContext(NonCancellable + io) {
            storage.exclusive(slug) { files.replace(temporary, it) }
            setState(slug, TafsirDownloadState.Downloaded)
        }
    }

    /** Moves [slug] from NotDownloaded to Queued; false when it is queued, downloading or installed already. */
    private fun claim(slug: String): Boolean {
        while (true) {
            val list = states.value
            when (list.stateOf(slug)) {
                TafsirDownloadState.Unavailable -> {
                    throw sourceUnavailable(slug)
                }

                TafsirDownloadState.NotDownloaded -> {
                    if (states.compareAndSet(list, list.with(slug, TafsirDownloadState.Queued))) return true
                }

                else -> {
                    return false
                }
            }
        }
    }

    /** Runs the scan unless it has run; true when it has. A failure is retried by the next call. */
    private suspend fun tryScan(): Boolean =
        try {
            ensureScanned()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (
            // The scan touches the platform's storage folder, which can fail in platform-specific ways; it runs
            // from [init] in the application scope, where an uncaught exception would crash the app.
            @Suppress("TooGenericExceptionCaught") _: Exception,
        ) {
            false
        }

    private suspend fun ensureScanned() {
        if (scanned.value) return
        scanLock.withLock {
            if (scanned.value) return
            // Nothing else changes [states] before [scanned] is set: every change waits for this scan first.
            states.value = withContext(io) { scan() }
            scanned.value = true
        }
    }

    private suspend fun scan(): CatalogStates {
        files.createDirectories(storage.directory())
        return DownloadableTafsirs.all.map { tafsir -> tafsir to stateOnDisk(tafsir.slug) }
    }

    /**
     * Whether [slug] is installed. A temporary file is what an attempt the app did not survive left behind, and
     * a file that is not this book's database is removed, so the book can be installed again.
     */
    private suspend fun stateOnDisk(slug: String): TafsirDownloadState =
        storage.exclusive(slug) { path ->
            deleteQuietly("$path.tmp")
            when {
                !files.exists(path) -> {
                    notInstalledState(slug)
                }

                problemWith(path, slug, thorough = false) == null -> {
                    TafsirDownloadState.Downloaded
                }

                else -> {
                    deleteQuietly(path)
                    notInstalledState(slug)
                }
            }
        }

    private suspend fun notInstalledState(slug: String): TafsirDownloadState =
        if (source.has(slug)) TafsirDownloadState.NotDownloaded else TafsirDownloadState.Unavailable

    /** Why [path] is not a usable database of [slug], or `null` when it is. */
    private suspend fun problemWith(
        path: String,
        slug: String,
        thorough: Boolean,
    ): String? {
        val database = ReadOnlyDatabase { path }
        return try {
            database.read { it.downloadedTafsirProblem(slug, thorough) }
        } catch (e: SQLiteException) {
            e.message ?: "not an SQLite database"
        } finally {
            withContext(NonCancellable) { database.close() }
        }
    }

    /** Deletes [path] if it can; for leftovers whose removal must not hide the error being reported. */
    private fun deleteQuietly(path: String) {
        try {
            files.delete(path)
        } catch (_: TafsirFileException) {
            // Left for the next start-up scan, which removes temporary files again.
        }
    }

    private suspend fun temporaryPathOf(slug: String): String = "${storage.pathFor(slug)}.tmp"

    private fun setState(
        slug: String,
        state: TafsirDownloadState,
    ) {
        states.update { it.with(slug, state) }
    }

    private companion object {
        const val PERCENT = 100
    }
}

private fun CatalogStates.stateOf(slug: String): TafsirDownloadState = first { it.first.slug == slug }.second

private fun CatalogStates.with(
    slug: String,
    state: TafsirDownloadState,
): CatalogStates = map { if (it.first.slug == slug) it.first to state else it }

private fun CatalogStates.installedSlugs(): Set<String> =
    filter { it.second == TafsirDownloadState.Downloaded }.mapTo(mutableSetOf()) { it.first.slug }

/** Downloaded books use negative ids, apart from the bundled ones (1..6); the catalog order keeps them stable. */
private fun DownloadableTafsir.toBook(): TafsirBook =
    TafsirBook(
        id = -(DownloadableTafsirs.all.indexOf(this) + 1),
        slug = slug,
        nameArabic = nameArabic,
        authorArabic = authorArabic,
    )
