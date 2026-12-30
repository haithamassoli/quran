package com.haithamassoli.aywabayan.data.study

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import com.haithamassoli.aywabayan.data.blockingDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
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
import okio.FileSystem
import okio.IOException
import okio.Path.Companion.toPath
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
 *   only then renamed over `<slug>.db`; the rename and the [TafsirDownloadState.Downloaded] state that follows
 *   it cannot be cancelled halfway. A failure or cancellation before that rename puts the book back in the state
 *   it was claimed from, whatever else fails on the way ([rollBack]), and removes only the temporary file. The
 *   copy runs in the application [scope], like the data pack's install: leaving the screen that asked for it
 *   does not stop it, and the caller still waits for it and gets its error.
 * - **Claiming and deleting** take turns on the book's [owners] lock. A deletion holds it from its first look at
 *   the state to the state it leaves, so a damaged book cannot be claimed for a reinstall in between (which the
 *   deletion would then overwrite with NotDownloaded, while the copy runs and a second request is let in); a
 *   reinstall asked for meanwhile claims the book once the deletion has finished or failed.
 * - **Reading and deleting** go through the per-book lock of [DownloadedTafsirStorage], so a deletion never
 *   closes a connection in use, and a reader never opens a file that is being replaced. A read that shows a
 *   file is wrong marks the book [TafsirDownloadState.Damaged]; one that merely failed changes nothing.
 *
 * @param onDeleted removes what was made from a book that is gone. It must not fail: the book is deleted either way.
 */
internal class DefaultDownloadedTafsirRepository(
    private val storage: DownloadedTafsirStorage,
    private val source: TafsirSource,
    private val files: TafsirFiles,
    private val scope: CoroutineScope,
    private val onDeleted: suspend (slug: String) -> Unit = {},
) : DownloadedTafsirRepository {
    private val disk = DownloadedTafsirDisk(storage, source, files)

    private val states: MutableStateFlow<CatalogStates> =
        MutableStateFlow(DownloadableTafsirs.all.map { it to TafsirDownloadState.NotDownloaded })
    override val tafsirs: StateFlow<CatalogStates> = states.asStateFlow()

    /** True once the scan has published the state of every book; never false again. */
    private val scanned = MutableStateFlow(false)
    private val scanLock = Mutex()

    // One copy at a time: progress stays meaningful, and two large copies do not compete for the disk.
    private val copyLock = Mutex()

    // Per book; held only for a claim, which does not suspend, and for a whole deletion. See the class comment.
    private val owners: Map<String, Mutex> = DownloadableTafsirs.all.associate { it.slug to Mutex() }

    override val onDevice: Flow<Map<String, TafsirDownloadState>> =
        combine(scanned, states) { done, list -> if (done) list.onDevice() else null }
            .filterNotNull()
            .distinctUntilChanged()
            // Without a scan there is nothing to report; say so rather than staying silent.
            .onStart { if (!tryScan()) emit(emptyMap()) }

    init {
        scope.launch { tryScan() }
    }

    override suspend fun download(slug: String) {
        requireNotNull(DownloadableTafsirs.find(slug)) { "$slug is not in the catalog" }
        ensureScanned()
        val previous = owners.getValue(slug).withLock { claim(slug) } ?: return
        // No suspension point between the claim and this launch, so a claimed book always reaches its roll-back.
        scope.async { installClaimed(slug, previous) }.await()
    }

    override suspend fun delete(slug: String) {
        requireNotNull(DownloadableTafsirs.find(slug)) { "$slug is not in the catalog" }
        ensureScanned()
        owners.getValue(slug).withLock {
            // Under the lock: a second delete may have finished while this one waited.
            if (!states.value.stateOf(slug).isOnDevice) return
            try {
                storage.exclusive(slug) { path ->
                    // Asked before the file goes, so nothing can fail between the deletion and its state.
                    val next = disk.notInstalledState(slug)
                    withContext(NonCancellable + blockingDispatcher) {
                        files.delete(path)
                        setState(slug, next)
                        onDeleted(slug)
                    }
                }
            } catch (e: TafsirFileException) {
                // The state was not touched, so a failed deletion leaves the book as it was.
                throw TafsirOperationException(TafsirOperationException.Reason.Storage, e.message.orEmpty(), e)
            }
        }
    }

    // Without the book's lock: a size read while the file is replaced is only stale until the next change.
    override suspend fun bytes(slug: String): Long {
        val path = storage.pathFor(slug).toPath()
        return withContext(blockingDispatcher) {
            try {
                FileSystem.SYSTEM.metadataOrNull(path)?.size ?: 0L
            } catch (_: IOException) {
                0L
            }
        }
    }

    override suspend fun downloadedTafsirs(
        key: AyahKey,
        slugs: Set<String>?,
    ): DownloadedTafsirTexts {
        ensureScanned()
        val entries = mutableListOf<TafsirEntry>()
        val issues = mutableListOf<TafsirIssue>()
        // One unreadable book must not hide the others: each is read, and fails, on its own.
        for ((tafsir, state) in states.value) {
            if (slugs != null && tafsir.slug !in slugs) continue
            val book = tafsir.toTafsirBook()
            when (state) {
                TafsirDownloadState.Damaged -> {
                    issues += TafsirIssue(book, damaged = true, detail = "damaged")
                }

                TafsirDownloadState.Downloaded -> {
                    when (val read = disk.readText(tafsir.slug, key)) {
                        is DownloadedTafsirDisk.Read.Text -> {
                            read.text?.let { entries += TafsirEntry(book, it) }
                        }

                        is DownloadedTafsirDisk.Read.Failed -> {
                            val damaged = read.check is DownloadedTafsirDisk.Check.Wrong
                            // Only while it is still installed as read: a deletion may have finished since.
                            if (damaged) {
                                states.update { list ->
                                    if (list.stateOf(tafsir.slug) != TafsirDownloadState.Downloaded) return@update list
                                    list.with(tafsir.slug, TafsirDownloadState.Damaged)
                                }
                            }
                            issues += TafsirIssue(book, damaged, detail = read.check.toString())
                        }
                    }
                }

                else -> {}
            }
        }
        return DownloadedTafsirTexts(entries, issues)
    }

    /**
     * Installs [slug], which the caller has claimed from [previous]. Any way out but the commit rolls it back, and
     * the error that ended the attempt is the one thrown: what fails during the roll-back is attached to it as
     * suppressed, never in its place.
     */
    private suspend fun installClaimed(
        slug: String,
        previous: TafsirDownloadState,
    ) {
        var temporary: String? = null
        var committed = false
        // runCatching, not finally: the roll-back needs the failure, to attach its own to it.
        val outcome =
            runCatching {
                val staged = disk.temporaryPathOf(slug).also { temporary = it }
                copyLock.withLock { install(slug, staged) { committed = true } }
            }
        val failure = outcome.exceptionOrNull() ?: return
        val reported =
            if (failure is TafsirFileException) {
                TafsirOperationException(TafsirOperationException.Reason.Storage, failure.message.orEmpty(), failure)
            } else {
                failure
            }
        if (!committed) {
            withContext(NonCancellable + blockingDispatcher) { rollBack(slug, previous, temporary) }
                .forEach(reported::addSuppressed)
        }
        throw reported
    }

    /**
     * Returns [slug] from Queued or Downloading to [previous], or to the right not-installed state, and removes
     * the attempt's [temporary] file. Never throws: the state is set whatever fails, and the failures are
     * returned. The state comes last, as setting it lets a new attempt start and write its own temporary file.
     */
    private suspend fun rollBack(
        slug: String,
        previous: TafsirDownloadState,
        temporary: String?,
    ): List<Exception> {
        val problems = mutableListOf<Exception>()
        if (temporary != null) bestEffort(problems) { files.delete(temporary) }
        val next =
            if (previous == TafsirDownloadState.Damaged) {
                // Nothing touched the installed file before the commit, so it is there and as damaged as it was.
                previous
            } else {
                // When even the source cannot be asked, the next attempt asks it again and reports its error.
                bestEffort(problems) { disk.notInstalledState(slug) } ?: TafsirDownloadState.NotDownloaded
            }
        setState(slug, next)
        return problems
    }

    /**
     * Copies, checks and commits [slug], calling [onCommitted] in the same uncancellable step as the commit; the
     * caller holds [copyLock]. A flag rather than the state tells the caller about the commit, since by the time
     * it looks, a deletion and a new request may have changed the state again.
     */
    private suspend fun install(
        slug: String,
        temporary: String,
        onCommitted: () -> Unit,
    ) {
        setState(slug, TafsirDownloadState.Downloading(0f))
        withContext(blockingDispatcher) {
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
            val check = disk.check(temporary, slug, thorough = true)
            if (check !is DownloadedTafsirDisk.Check.Sound) {
                throw TafsirOperationException(TafsirOperationException.Reason.InvalidFile, "$slug: $check")
            }
        }
        // The last point where cancelling leaves the previous file and state as they were.
        currentCoroutineContext().ensureActive()
        withContext(NonCancellable + blockingDispatcher) {
            storage.exclusive(slug) { files.replace(temporary, it) }
            setState(slug, TafsirDownloadState.Downloaded)
            onCommitted()
        }
    }

    /**
     * Moves [slug] to Queued from NotDownloaded or Damaged and returns the state it left; `null` when it is
     * queued, downloading or installed already. The caller holds the book's [owners] lock.
     */
    private fun claim(slug: String): TafsirDownloadState? {
        while (true) {
            val list = states.value
            when (val state = list.stateOf(slug)) {
                TafsirDownloadState.Unavailable -> {
                    throw sourceUnavailable(slug)
                }

                TafsirDownloadState.NotDownloaded, TafsirDownloadState.Damaged -> {
                    if (states.compareAndSet(list, list.with(slug, TafsirDownloadState.Queued))) return state
                }

                else -> {
                    return null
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
            states.value = withContext(blockingDispatcher) { disk.scan() }
            scanned.value = true
        }
    }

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

private val TafsirDownloadState.isOnDevice: Boolean
    get() = this == TafsirDownloadState.Downloaded || this == TafsirDownloadState.Damaged

private fun CatalogStates.onDevice(): Map<String, TafsirDownloadState> =
    filter { it.second.isOnDevice }.associate { it.first.slug to it.second }

/** Runs [action], adding what it throws to [problems] instead; for a roll-back that has to reach its end. */
private inline fun <T> bestEffort(
    problems: MutableList<Exception>,
    action: () -> T,
): T? =
    try {
        action()
    } catch (
        // The roll-back runs platform file and source code that can fail in ways common code cannot name, and
        // must still restore the book's state; what it catches is reported with the original error.
        @Suppress("TooGenericExceptionCaught") e: Exception,
    ) {
        problems += e
        null
    }
