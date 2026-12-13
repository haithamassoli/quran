package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import com.haithamassoli.aywabayan.data.study.TafsirOperationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

internal data class TafsirManagerUiState(
    val items: List<Pair<DownloadableTafsir, TafsirDownloadState>>,
    /** A failure to tell the reader about once; the screen calls [TafsirManagerViewModel.messageShown] after. */
    val message: TafsirManagerMessage? = null,
)

/** Why the last download or deletion failed, worded for the reader by the screen. */
internal enum class TafsirManagerMessage {
    /** The book has no source on this device yet. */
    SourceUnavailable,

    Network,

    /** The downloaded file is not the requested book. */
    InvalidFile,

    /** Writing the book failed, e.g. the disk is full; also used for errors the repository did not classify. */
    DownloadFailed,

    /** The book's file could not be removed; it stays installed. */
    DeleteFailed,
}

/**
 * State of the tafsir management screen: the catalog of downloadable tafsirs paired with each one's download
 * state, and the message of the last failed action. The repository keeps each book's state right after a
 * failure, so the screen only needs the message.
 */
internal class TafsirManagerViewModel(
    private val repository: DownloadedTafsirRepository,
    logger: Logger,
) : ViewModel() {
    private val log = logger.withTag("TafsirManager")
    private val message = MutableStateFlow<TafsirManagerMessage?>(null)

    val state: StateFlow<TafsirManagerUiState> =
        combine(repository.tafsirs, message, ::TafsirManagerUiState)
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                TafsirManagerUiState(repository.tafsirs.value),
            )

    fun download(slug: String) {
        viewModelScope.launch {
            val reason = runAction("Download of $slug") { repository.download(slug) } ?: return@launch
            message.value =
                when (reason) {
                    TafsirOperationException.Reason.SourceUnavailable -> TafsirManagerMessage.SourceUnavailable
                    TafsirOperationException.Reason.Network -> TafsirManagerMessage.Network
                    TafsirOperationException.Reason.InvalidFile -> TafsirManagerMessage.InvalidFile
                    TafsirOperationException.Reason.Storage -> TafsirManagerMessage.DownloadFailed
                }
        }
    }

    fun delete(slug: String) {
        viewModelScope.launch {
            runAction("Deletion of $slug") { repository.delete(slug) } ?: return@launch
            message.value = TafsirManagerMessage.DeleteFailed
        }
    }

    /** The screen has shown [TafsirManagerUiState.message]; it must not be shown again. */
    fun messageShown() {
        message.value = null
    }

    /**
     * Runs [action] and returns why it failed, or `null` when it succeeded. An exception the repository did not
     * wrap in [TafsirOperationException] is a bug or a platform error; it counts as a storage failure, so the
     * reader still learns that the action did not happen.
     */
    private suspend fun runAction(
        what: String,
        action: suspend () -> Unit,
    ): TafsirOperationException.Reason? =
        try {
            action()
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: TafsirOperationException) {
            log.w(e) { "$what failed: ${e.reason}" }
            e.reason
        } catch (
            // Platform file APIs throw IOException, SecurityException and others that common code cannot name;
            // the screen reports a failure instead of crashing.
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            log.e(e) { "$what failed with an unexpected error" }
            TafsirOperationException.Reason.Storage
        }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
