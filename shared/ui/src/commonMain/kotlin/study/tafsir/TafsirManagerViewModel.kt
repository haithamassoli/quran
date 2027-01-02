package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import com.haithamassoli.aywabayan.data.study.TafsirOperationException
import com.haithamassoli.aywabayan.ui.listening.inBackgroundTime
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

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
 * state, and a message for each failed action. The repository keeps each book's state right after a failure, so the
 * screen only needs the message.
 */
internal class TafsirManagerViewModel(
    private val repository: DownloadedTafsirRepository,
    logger: Logger,
    private val inBackgroundTime: suspend (suspend () -> Boolean) -> Boolean = ::inBackgroundTime,
) : ViewModel() {
    private val log = logger.withTag("TafsirManager")

    val tafsirs: StateFlow<List<ManagedTafsir>> = repository.tafsirs

    private val mutableMessages = Channel<TafsirManagerMessage>(Channel.BUFFERED)

    /** Each failure once, for the screen to say: two downloads that fail together are two messages. */
    val messages: Flow<TafsirManagerMessage> = mutableMessages.receiveAsFlow()

    fun download(slug: String) {
        viewModelScope.launch {
            var failure: TafsirOperationException.Reason? = null
            inBackgroundTime {
                failure = runAction("Download of $slug") { repository.download(slug) }
                failure == null
            }
            val reason = failure ?: return@launch
            mutableMessages.send(
                when (reason) {
                    TafsirOperationException.Reason.SourceUnavailable -> TafsirManagerMessage.SourceUnavailable
                    TafsirOperationException.Reason.Network -> TafsirManagerMessage.Network
                    TafsirOperationException.Reason.InvalidFile -> TafsirManagerMessage.InvalidFile
                    TafsirOperationException.Reason.Storage -> TafsirManagerMessage.DownloadFailed
                },
            )
        }
    }

    fun delete(slug: String) {
        viewModelScope.launch {
            runAction("Deletion of $slug") { repository.delete(slug) } ?: return@launch
            mutableMessages.send(TafsirManagerMessage.DeleteFailed)
        }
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
