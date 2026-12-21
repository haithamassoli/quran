package com.haithamassoli.aywabayan.ui.listening

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.practice.Reciter
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.data.listening.ListeningLibrary
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Keep downloads alive when the sheet closes. Each reciter has at most one writer, including deletion. */
internal class ListeningStore(
    private val library: ListeningLibrary,
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<ListeningState>,
) {
    /** The last job of each reciter, whatever it does: the next one waits for it. */
    private val jobs = mutableMapOf<Reciter, Job>()

    /** The recount after a cancel, which a new download waits for rather than taking for a running download. */
    private val recounts = mutableMapOf<Reciter, Job>()

    init {
        scope.launch {
            // Counted first and published at once: one new state rather than one per reciter, each of which every
            // reader of the state would see (the reader screen opens with this store).
            // A reciter without a folder has nothing downloaded: one listing instead of one per reciter, which on
            // iOS meant 415 file system calls per launch. Without the listing every reciter is counted, as before.
            val folders = attempt { library.reciterFolders() }
            val found =
                Reciters.all.associateWith { reciter ->
                    val count =
                        if (folders != null && reciter.id !in folders) 0 else attempt { library.downloaded(reciter.id) }
                    DownloadState(count ?: 0, failed = count == null)
                }
            state.update { it.copy(downloads = it.downloads + (found - jobs.keys)) }
        }
    }

    fun download(reciter: Reciter) {
        val previous = jobs[reciter]
        if (previous?.isActive == true && previous !== recounts[reciter]) return
        jobs[reciter] =
            scope.launch {
                publish(reciter, status(reciter).copy(active = true, failed = false, removalFailed = false))
                // A cancelled download may still be writing until its next suspension point, and a per-surah
                // reciter's partial file is outside the disk lock: its cleanup could delete this one's.
                previous.awaitStopped()
                val result =
                    attempt {
                        library.download(reciter.id) { count ->
                            withContext(Dispatchers.Main.immediate) {
                                publish(reciter, DownloadState(count, active = true))
                            }
                        }
                    }
                publish(reciter, status(reciter).copy(active = false, failed = result == null))
            }
    }

    /**
     * Stops the download, then counts what is on the disk once its writer has stopped: a file it finished just
     * before the cancel is kept, while its report of it may never have arrived. The count is the reciter's next job,
     * so a download or a removal asked meanwhile waits for it and is never overwritten by it.
     */
    fun cancel(reciter: Reciter) {
        val stopping = jobs[reciter]?.takeIf { it.isActive }
        stop(reciter)
        if (stopping == null) return
        val recount =
            scope.launch {
                stopping.awaitStopped()
                val count = attempt { library.downloaded(reciter.id) } ?: return@launch
                publish(reciter, status(reciter).copy(count = count))
            }
        jobs[reciter] = recount
        recounts[reciter] = recount
    }

    private fun stop(reciter: Reciter) {
        jobs[reciter]?.cancel()
        publish(reciter, status(reciter).copy(active = false))
    }

    fun remove(reciter: Reciter) {
        val previous = jobs[reciter]
        // A pending recount is cancelled, so it cannot publish the count this removes; waiting for it still waits for
        // the writer behind it.
        stop(reciter)
        jobs[reciter] =
            scope.launch {
                previous.awaitStopped()
                val removed = attempt { library.remove(reciter.id) }
                publish(reciter, if (removed == null) status(reciter).copy(removalFailed = true) else DownloadState())
            }
    }

    /**
     * Waits for this older job even when the caller is cancelled meanwhile: a job that stopped waiting would end
     * first, and the next one, which waits only for it, would start beside this one. Each job waits only for an
     * older one, so it cannot deadlock.
     */
    private suspend fun Job?.awaitStopped() {
        if (this == null) return
        withContext(NonCancellable) { join() }
        currentCoroutineContext().ensureActive()
    }

    private fun status(reciter: Reciter) = state.value.downloads[reciter] ?: DownloadState()

    private fun publish(
        reciter: Reciter,
        status: DownloadState,
    ) {
        state.update { it.copy(downloads = it.downloads + (reciter to status)) }
    }
}

internal suspend fun <T> attempt(block: suspend () -> T): T? =
    attemptOrNull(block) { error ->
        currentCoroutineContext().ensureActive()
        Logger.w { "Listening operation failed: ${error::class.simpleName}" }
    }
