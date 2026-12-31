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

/**
 * Keeps downloads alive when the sheet closes. A reciter's download is a queue of surahs that one writer empties, one
 * surah after the other: the whole recitation is all the surahs still missing. Each reciter has at most one writer,
 * including the deletion of the whole recitation.
 *
 * The one owner of the queues and of the jobs that write them, hence its many functions: split up, two classes would
 * guard the same state.
 */
@Suppress("TooManyFunctions")
internal class ListeningStore(
    private val library: ListeningLibrary,
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<ListeningState>,
    private val inBackgroundTime: suspend (suspend () -> Boolean) -> Boolean = { it() },
) {
    /**
     * The last job of each reciter, whatever it does: the next one waits for it. While the reciter's queue has a
     * surah, it is the writer.
     */
    private val jobs = mutableMapOf<Reciter, Job>()

    /** The last deletion of single surahs of each reciter, which may run beside its writer: see [counted]. */
    private val removals = mutableMapOf<Reciter, Job>()

    init {
        scope.launch {
            // Counted first and published at once: one new state rather than one per reciter, each of which every
            // reader of the state would see (the reader screen opens with this store).
            // A reciter without a folder has nothing downloaded: one listing instead of one per reciter, which on
            // iOS meant 415 file system calls per launch. Without the listing every reciter is counted, as before.
            val folders = attempt { library.reciterFolders() }
            val found =
                Reciters.all.associateWith { reciter ->
                    val saved =
                        if (folders != null && reciter.id !in folders) {
                            emptyMap()
                        } else {
                            attempt { library.downloaded(reciter.id) }
                        }
                    DownloadState(saved.orEmpty(), failed = saved == null, total = reciter.ayahCount)
                }
            state.update { it.copy(downloads = it.downloads + (found - jobs.keys)) }
        }
    }

    /** The whole recitation: every surah of the voice still missing, after those already asked for. */
    fun download(reciter: Reciter) {
        val status = status(reciter)
        val missing = reciter.surahs.filterNot { status.has(it) || it in status.queue }
        enqueue(reciter, status.copy(queue = status.queue + missing, whole = true))
    }

    /**
     * One surah, after those asked for before it. While the whole recitation downloads, the surah is brought forward
     * instead of waiting for its turn.
     */
    fun download(
        reciter: Reciter,
        surah: Int,
    ) {
        val status = status(reciter)
        val asked = surah in status.picked && surah in status.queue
        if (!reciter.recites(surah) || status.has(surah) || asked) return
        val picked = status.picked + surah
        val queue =
            if (surah == status.queue.firstOrNull()) {
                status.queue
            } else {
                val rest = status.queue - surah
                // The first one is being written, and stays first even when nobody picked it.
                val (ahead, behind) = rest.drop(1).partition { it in picked }
                rest.take(1) + ahead + surah + behind
            }
        enqueue(reciter, status.copy(queue = queue, picked = picked))
    }

    /** Publishes [asked], whose queue has grown, and starts a writer unless one is at work on it. */
    private fun enqueue(
        reciter: Reciter,
        asked: DownloadState,
    ) {
        val running = status(reciter).active
        val failed = asked.failedSurahs - asked.queue.toSet()
        publish(reciter, asked.copy(failed = false, failedSurahs = failed, removalFailed = false))
        if (!running) write(reciter)
    }

    /** Empties the reciter's queue. The queue may grow or lose waiting surahs meanwhile. */
    private fun write(reciter: Reciter) {
        val previous = jobs[reciter]
        jobs[reciter] =
            scope.launch {
                // A cancelled download may still be writing until its next suspension point, and a per-surah
                // reciter's partial file is outside the disk lock: its cleanup could delete this one's.
                previous.awaitStopped()
                // Around the whole queue: iOS could stop the app in a gap between two surahs.
                val done =
                    inBackgroundTime {
                        attempt {
                            // Counted again: the writer before may have finished a file it never reported, and the
                            // first count of all may not have come yet.
                            val saved = counted(reciter)
                            update(reciter) { it.copy(saved = saved) }
                            update(reciter) { status -> status.copy(queue = status.queue.filterNot(status::has)) }
                            while (true) {
                                val surah = status(reciter).queue.firstOrNull() ?: break
                                fetch(reciter, surah)
                            }
                        } != null
                    }
                update(reciter) { if (done) it.rested() else it.givenUp() }
            }
    }

    private suspend fun fetch(
        reciter: Reciter,
        surah: Int,
    ) {
        library.download(reciter.id, surah) { step ->
            withContext(Dispatchers.Main.immediate) {
                update(reciter) {
                    // The ayahs of an earlier download are walked over again, and are there meanwhile.
                    val ayahs = maxOf(it.saved[surah] ?: 0, step.ayahs)
                    val saved = if (ayahs > 0) it.saved + (surah to ayahs) else it.saved
                    it.copy(saved = saved, progress = step.fraction)
                }
            }
        }
        update(reciter) { it.copy(queue = it.queue - surah, progress = 0f) }
    }

    /** Stops the reciter's download, whatever was asked for. The ayahs it finished stay. */
    fun cancel(reciter: Reciter) {
        if (status(reciter).active) recount(reciter)
    }

    /** Takes one surah out of the download and goes on with the others. */
    fun cancel(
        reciter: Reciter,
        surah: Int,
    ) {
        val status = status(reciter)
        if (surah !in status.queue) return
        val left = status.copy(queue = status.queue - surah, picked = status.picked - surah)
        when {
            surah != status.queue.first() -> {
                publish(reciter, left)
            }

            left.active -> {
                jobs[reciter]?.cancel()
                publish(reciter, left.copy(progress = 0f))
                write(reciter)
            }

            else -> {
                recount(reciter)
            }
        }
    }

    /**
     * Stops the writer, then counts what is on the disk once it has: a file it finished just before is kept, while
     * its report of it may never have arrived. The count is the reciter's next job, so a download or a removal asked
     * meanwhile waits for it and is never overwritten by it.
     */
    private fun recount(reciter: Reciter) {
        val stopping = jobs[reciter]
        stop(reciter)
        jobs[reciter] =
            scope.launch {
                stopping.awaitStopped()
                val saved = attempt { counted(reciter) } ?: return@launch
                update(reciter) { it.copy(saved = saved) }
            }
    }

    private fun stop(reciter: Reciter) {
        jobs[reciter]?.cancel()
        update(reciter) { it.rested() }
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
                update(reciter) {
                    when {
                        removed == null -> it.copy(removalFailed = true)

                        // Asked for meanwhile: its writer waits for this job.
                        it.active -> it.copy(saved = emptyMap())

                        else -> DownloadState(total = reciter.ayahCount)
                    }
                }
            }
    }

    /**
     * Deletes one surah. It may run beside the writer, which never touches a surah that is on the device: the surah
     * can only be asked for again once this has published that it is gone.
     */
    fun remove(
        reciter: Reciter,
        surah: Int,
    ) {
        if (surah in status(reciter).queue) return
        val previous = removals[reciter]
        removals[reciter] =
            scope.launch {
                previous?.join()
                val removed = attempt { library.remove(reciter.id, surah) } != null
                // One that failed midway may have deleted some of the ayahs.
                val left = if (removed) emptyMap() else attempt { library.downloaded(reciter.id) }
                update(reciter) {
                    val ayahs = if (left == null) it.saved[surah] else left[surah]
                    val others = it.saved - surah
                    it.copy(
                        saved = if (ayahs == null) others else others + (surah to ayahs),
                        removalFailed = !removed,
                    )
                }
            }
    }

    /** What is on the disk, never as it was before a surah's deletion that has since been published. */
    private suspend fun counted(reciter: Reciter): Map<Int, Int> {
        while (true) {
            val removal = removals[reciter]
            removal?.join()
            val saved = library.downloaded(reciter.id)
            if (removals[reciter] === removal) return saved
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

    private fun status(reciter: Reciter) = state.value.download(reciter)

    private fun update(
        reciter: Reciter,
        change: (DownloadState) -> DownloadState,
    ) = publish(reciter, change(status(reciter)))

    private fun publish(
        reciter: Reciter,
        status: DownloadState,
    ) {
        state.update { it.copy(downloads = it.downloads + (reciter to status)) }
    }
}

/** With nothing left to download, or nothing more wanted. */
private fun DownloadState.rested() = copy(queue = emptyList(), progress = 0f, picked = emptySet(), whole = false)

/**
 * After a surah would not download: the connection is gone or the disk is full, so those after it are given up too.
 * Only the surahs picked, and the one that failed, say so on their rows.
 */
private fun DownloadState.givenUp() =
    rested().copy(
        failed = true,
        failedSurahs = failedSurahs + queue.filterIndexed { place, surah -> place == 0 || surah in picked },
    )

internal suspend fun <T> attempt(block: suspend () -> T): T? =
    attemptOrNull(block) { error ->
        currentCoroutineContext().ensureActive()
        Logger.w { "Listening operation failed: ${error::class.simpleName}" }
    }
