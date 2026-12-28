package com.haithamassoli.aywabayan.ui.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haithamassoli.aywabayan.core.practice.Reciter
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.data.listening.ListeningLibrary
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import com.haithamassoli.aywabayan.ui.listening.DownloadState
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.listening.attempt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A reciter in the downloads screen: its download as the listening store keeps it, and the bytes it takes. */
internal data class ReciterDownload(
    val reciter: Reciter,
    val status: DownloadState,
    /** On the device: measured once the download rests, estimated from the ayahs while it runs. 0 when none. */
    val bytes: Long,
) {
    /** Some of it is on the device, or it is on its way there. */
    val onDevice: Boolean get() = status.active || status.count > 0

    val complete: Boolean get() = status.complete
}

/**
 * The recitations half of the downloads screen. Every download, cancel and removal goes through the app's
 * [ListeningController], so a reciter keeps its single writer whether the listening sheet or this screen asked;
 * this view model only adds what the files weigh. The tafsirs half is the tafsir manager's own view model; this
 * one only weighs their files, each time a book is installed, found damaged or deleted. The tajweed mushaf is the
 * app's one [TajweedDownload], which the key of its colours shows too.
 *
 * Sizes are measured from the disk only when a reciter's download rests with other ayahs: walking thousands of files
 * for every ayah of a running download would compete with it. While it runs, its size grows with its ayahs.
 */
internal class DownloadsViewModel(
    private val controller: ListeningController,
    private val library: ListeningLibrary,
    private val books: DownloadedTafsirRepository,
    private val mushaf: TajweedDownload,
) : ViewModel() {
    private val measured = MutableStateFlow<Map<Reciter, Measured>>(emptyMap())

    val reciters: StateFlow<List<ReciterDownload>> =
        combine(controller.state.map { it.downloads }.distinctUntilChanged(), measured) { downloads, sizes ->
            Reciters.all.map { reciter ->
                val status = downloads[reciter] ?: DownloadState(total = reciter.ayahCount)
                ReciterDownload(reciter, status, reciterBytes(reciter, status, sizes[reciter]))
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            Reciters.all.map {
                ReciterDownload(it, DownloadState(total = it.ayahCount), 0)
            },
        )

    /**
     * The bytes of each tafsir with a file on the device, by slug. A damaged book being downloaded again keeps its
     * copy until the new one replaces it, so it is weighed while queued or downloading too; a book downloaded for
     * the first time has no file yet and weighs nothing. Weighed again when a book changes stage, not on progress.
     */
    val tafsirBytes: StateFlow<Map<String, Long>> =
        books.tafsirs
            .map { list -> list.mapNotNull { (book, state) -> state.stage()?.let { book.slug to it } }.toMap() }
            .distinctUntilChanged()
            .map { stages ->
                stages.keys
                    .associateWith { slug -> attempt { books.bytes(slug) } ?: 0L }
                    .filterValues { it > 0 }
            }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    init {
        viewModelScope.launch {
            controller.state
                .map { state ->
                    state.downloads.filterValues { !it.active && it.count > 0 }.mapValues { it.value.saved }
                }.distinctUntilChanged()
                .collectLatest { resting ->
                    // A measure belongs to one resting download: one removed or running again is measured anew.
                    measured.update { sizes -> sizes.filterKeys { it in resting } }
                    resting.forEach { (reciter, saved) ->
                        if (measured.value[reciter]?.saved == saved) return@forEach
                        val bytes = attempt { library.bytes(reciter.id) } ?: return@forEach
                        measured.update { it + (reciter to Measured(saved, bytes)) }
                    }
                }
        }
    }

    val tajweed: StateFlow<TajweedStatus> = mushaf.status

    fun downloadTajweed() = mushaf.download()

    fun cancelTajweed() = mushaf.cancel()

    fun removeTajweed() = mushaf.remove()

    fun download(reciter: Reciter) = controller.download(reciter)

    fun cancel(reciter: Reciter) = controller.cancelDownload(reciter)

    fun remove(reciter: Reciter) = controller.removeDownload(reciter)

    /** Stops what is running and deletes every reciter with recordings on the device. */
    fun removeAll() {
        reciters.value.filter { it.onDevice }.forEach { controller.removeDownload(it.reciter) }
    }
}

/** The bytes found on the disk when the reciter's download rested with the ayahs of [saved], by surah. */
private data class Measured(
    val saved: Map<Int, Int>,
    val bytes: Long,
)

/**
 * What a reciter takes on the device: the measure taken with its current ayahs, else the catalog's size in proportion
 * to the ayahs it has (a running download, or one whose measure has not come yet).
 */
private fun reciterBytes(
    reciter: Reciter,
    status: DownloadState,
    measured: Measured?,
): Long =
    when {
        status.count == 0 -> 0
        !status.active && measured?.saved == status.saved -> measured.bytes
        else -> reciter.downloadBytes * status.count.coerceAtMost(status.total) / status.total
    }

/** A tafsir's state without its progress, or null when it can have no file on the device. */
private fun TafsirDownloadState.stage(): Any? =
    when (this) {
        TafsirDownloadState.Downloaded, TafsirDownloadState.Damaged -> this
        TafsirDownloadState.Queued, is TafsirDownloadState.Downloading -> TafsirDownloadState.Queued
        else -> null
    }
