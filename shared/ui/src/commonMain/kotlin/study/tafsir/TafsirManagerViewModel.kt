package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

internal data class TafsirManagerUiState(
    val items: List<Pair<DownloadableTafsir, TafsirDownloadState>>,
)

/**
 * State of the tafsir management screen: the catalog of downloadable tafsirs paired with each one's download
 * state. Actions are fire-and-forget; errors are logged and the state reverts.
 */
internal class TafsirManagerViewModel(
    private val repository: DownloadedTafsirRepository,
    logger: Logger,
) : ViewModel() {
    private val log = logger.withTag("TafsirManager")

    val state: StateFlow<TafsirManagerUiState> =
        repository.tafsirs
            .map { TafsirManagerUiState(it) }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                TafsirManagerUiState(repository.tafsirs.value),
            )

    fun download(slug: String) {
        viewModelScope.launch {
            try {
                repository.download(slug)
            } catch (e: CancellationException) {
                throw e
            } catch (
                // File copy can fail with IOException, SecurityException or platform-specific errors;
                // the UI degrades by logging and reverting the state instead of crashing.
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                log.w(e) { "Download of $slug failed" }
            }
        }
    }

    fun delete(slug: String) {
        viewModelScope.launch {
            try {
                repository.delete(slug)
            } catch (e: CancellationException) {
                throw e
            } catch (
                // Deletion can fail with IOException or SecurityException; same rationale as above.
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                log.w(e) { "Deletion of $slug failed" }
            }
        }
    }
}
