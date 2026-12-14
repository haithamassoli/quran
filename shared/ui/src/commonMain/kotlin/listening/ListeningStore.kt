package com.haithamassoli.aywabayan.ui.listening

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.listening.ListeningLibrary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
    private val jobs = mutableMapOf<Reciter, Job>()

    init {
        scope.launch {
            for (reciter in Reciter.entries) {
                val count = attempt { library.downloaded(reciter.id) }
                if (reciter !in jobs) publish(reciter, DownloadState(count ?: 0, failed = count == null))
            }
        }
    }

    fun download(reciter: Reciter) {
        if (jobs[reciter]?.isActive == true) return
        jobs[reciter] =
            scope.launch {
                publish(reciter, status(reciter).copy(active = true, failed = false))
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

    fun cancel(reciter: Reciter) {
        jobs[reciter]?.cancel()
        publish(reciter, status(reciter).copy(active = false))
    }

    fun remove(reciter: Reciter) {
        val previous = jobs[reciter]
        cancel(reciter)
        jobs[reciter] =
            scope.launch {
                previous?.join()
                val removed = attempt { library.remove(reciter.id) }
                publish(reciter, if (removed == null) status(reciter).copy(failed = true) else DownloadState())
            }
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
    try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (
        // Ktor's Darwin and Android engines and native storage report different exception types.
        @Suppress("TooGenericExceptionCaught") error: Exception,
    ) {
        currentCoroutineContext().ensureActive()
        Logger.w { "Listening operation failed: ${error::class.simpleName}" }
        null
    }
