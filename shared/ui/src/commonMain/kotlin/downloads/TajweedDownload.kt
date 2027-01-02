package com.haithamassoli.aywabayan.ui.downloads

import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.data.mushaf.SavedFonts
import com.haithamassoli.aywabayan.data.mushaf.TajweedFonts
import com.haithamassoli.aywabayan.ui.listening.attempt
import com.haithamassoli.aywabayan.ui.listening.inBackgroundTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The tajweed mushaf on the device: what is kept of it, and what its download is doing. */
internal data class TajweedStatus(
    val saved: SavedFonts = SavedFonts(),
    val active: Boolean = false,
    /** The last download stopped before its end: the connection as a rule, a full disk now and then. */
    val failed: Boolean = false,
    val removalFailed: Boolean = false,
) {
    val complete: Boolean get() = saved.pages >= Mushaf.PAGE_COUNT

    /**
     * All is there but the pages whose fonts did not match. Asking again stays possible: an update of the app may
     * bring their fonts, and so may a server that has caught up with an update.
     */
    val onlyChangedLeft: Boolean
        get() = !complete && saved.pages > 0 && saved.pages + saved.changed >= Mushaf.PAGE_COUNT

    /** Some of it is on the device, or it is on its way there. */
    val onDevice: Boolean get() = active || saved.pages > 0
}

/** The files behind [TajweedDownload]: the fonts of the data layer, with the digests the app pairs them with. */
internal interface TajweedFiles {
    suspend fun saved(): SavedFonts

    suspend fun download(progress: suspend (SavedFonts) -> Unit)

    suspend fun remove()
}

internal class IndexedTajweedFiles(
    private val fonts: TajweedFonts,
    private val digests: suspend () -> List<String>,
) : TajweedFiles {
    override suspend fun saved() = fonts.saved(digests())

    override suspend fun download(progress: suspend (SavedFonts) -> Unit) = fonts.download(digests(), progress)

    override suspend fun remove() = fonts.removeDownload()
}

/**
 * The download of the whole tajweed mushaf, one for the app: it goes on when the screen that asked for it closes,
 * and the downloads screen and the key of the colours show the same one.
 *
 * What the reader asks runs one at a time. A new request cancels the one before and waits until it has stopped
 * ([collectLatest]), so a deletion never meets a download still writing; a deletion itself always runs to its end.
 */
internal class TajweedDownload(
    private val files: TajweedFiles,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val inBackgroundTime: suspend (suspend () -> Boolean) -> Boolean = ::inBackgroundTime,
) {
    private enum class Request { COUNT, DOWNLOAD, REMOVE }

    private val requests = Channel<Request>(Channel.UNLIMITED)
    private val state = MutableStateFlow(TajweedStatus())

    val status: StateFlow<TajweedStatus> = state.asStateFlow()

    init {
        requests.trySend(Request.COUNT)
        scope.launch {
            requests.receiveAsFlow().collectLatest { request ->
                when (request) {
                    Request.COUNT -> count()
                    Request.DOWNLOAD -> fetch()
                    Request.REMOVE -> withContext(NonCancellable) { delete() }
                }
            }
        }
    }

    fun download() {
        if (state.value.active) return
        state.update { it.copy(active = true, failed = false, removalFailed = false) }
        requests.trySend(Request.DOWNLOAD)
    }

    /** Stops the download and keeps the pages it has, counted once its last write has ended. */
    fun cancel() {
        state.update { it.copy(active = false) }
        requests.trySend(Request.COUNT)
    }

    fun remove() {
        state.update { it.copy(active = false, failed = false, removalFailed = false) }
        requests.trySend(Request.REMOVE)
    }

    private suspend fun count() {
        val saved = attempt { files.saved() } ?: return
        // Only the pages: a download may have been asked for meanwhile, and is about to start.
        state.update { it.copy(saved = saved) }
    }

    private suspend fun fetch() {
        val done =
            inBackgroundTime {
                attempt { files.download { saved -> state.update { it.copy(saved = saved) } } } !=
                    null
            }
        state.update { it.copy(active = false, failed = !done) }
    }

    private suspend fun delete() {
        val done = attempt { files.remove() }
        // Some pages may be left when it failed, so it counts them rather than showing none.
        val left = if (done != null) SavedFonts() else attempt { files.saved() }
        state.update { it.copy(saved = left ?: it.saved, removalFailed = done == null) }
    }
}

/** What can be asked of the tajweed mushaf. Without [remove] the row offers no deletion. */
internal class TajweedActions(
    val download: () -> Unit,
    val cancel: () -> Unit,
    val remove: (() -> Unit)? = null,
)

/**
 * What the 604 fonts weigh together, as their server gives it (2026-12-24). It only announces the download: what is
 * on the device is measured.
 */
internal const val TAJWEED_BYTES = 166_996_236L
