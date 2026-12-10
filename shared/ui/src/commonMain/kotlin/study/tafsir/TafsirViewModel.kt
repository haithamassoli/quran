package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.data.study.TafsirIssue
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.study.StudySession
import com.haithamassoli.aywabayan.ui.study.TafsirScreen
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal sealed interface TafsirUiState {
    data object Loading : TafsirUiState

    /** Nothing could be read from the pack. */
    data object Unavailable : TafsirUiState

    data class Loaded(
        /** Uthmani text of the ayah, or `null` when it could not be read. */
        val ayahText: String?,
        val sections: List<TafsirSection>,
        val selected: TafsirSectionKey,
        /** Downloaded books that could not be read for this ayah; their tabs are missing. */
        val issues: List<TafsirIssue> = emptyList(),
    ) : TafsirUiState {
        val selectedSection: TafsirSection get() = sections.first { it.key == selected }
    }
}

/**
 * State of [TafsirScreen] for one [ayah]: all tafsir books plus the ayah's i'rab and occasions of revelation.
 * Opens on the section picked last in this session ([StudySession]), else on المختصر.
 *
 * The bundled books are read once and shown as soon as they are ready. The downloaded ones are read again each
 * time a book is installed or deleted, because the management screen is pushed on top of this screen's
 * navigation entry: coming back keeps this view model, and it has to pick up the change itself. Download
 * progress does not reload anything, which is why this follows [DownloadedTafsirRepository.onDevice] and not
 * [DownloadedTafsirRepository.tafsirs]. A book that could not be read is named on the screen, with [retry] for
 * a failure that may pass: nothing else would read it again while the set of books stays the same.
 *
 * @param parseDispatcher where the texts are parsed ([TafsirSection.document]): off the main thread, as one ayah
 *   has up to 400k characters over all its books.
 */
internal class TafsirViewModel(
    private val ayah: AyahKey,
    private val studyRepository: StudyRepository,
    private val downloadedTafsirRepository: DownloadedTafsirRepository,
    private val session: StudySession,
    logger: Logger,
    private val parseDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val log = logger.withTag("Tafsir")
    private val mutableState = MutableStateFlow<TafsirUiState>(TafsirUiState.Loading)
    val state: StateFlow<TafsirUiState> = mutableState.asStateFlow()

    /**
     * Whether the reader picked a tab on this screen. Until then the selection follows the remembered section,
     * so a remembered downloaded book is selected once the downloaded books arrive after the bundled ones.
     */
    private var picked = false

    /** Bumped by [retry] to read the downloaded books again. */
    private val attempts = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            val books = async { log.loadOrNull("tafsir books") { studyRepository.tafsirBooks() } }
            val entries = async { log.loadOrNull("tafsirs of $ayah") { studyRepository.tafsirs(ayah) } }
            val study = async { log.loadOrNull("study of $ayah") { studyRepository.ayah(ayah) } }
            val bookList = books.await().orEmpty()
            val entryList = entries.await().orEmpty()
            val ayahStudy = study.await()
            // Parsed once: a change in the downloaded books parses only theirs again (withDownloaded).
            val bundled =
                Bundled(
                    ayahText = ayahStudy?.textUthmani,
                    sections = withContext(parseDispatcher) { tafsirSections(bookList, entryList, ayahStudy) },
                )
            publish(bundled, bundled.sections, issues = emptyList())
            // collectLatest cancels a reload still running when the installed set changes again: it would
            // publish a stale set of books.
            combine(downloadedTafsirRepository.onDevice, attempts) { _, _ -> }.collectLatest {
                val downloaded =
                    log.loadOrNull("downloaded tafsirs of $ayah") { downloadedTafsirRepository.downloadedTafsirs(ayah) }
                downloaded?.issues?.forEach { issue ->
                    log.w { "${issue.book.slug} not read for $ayah (damaged: ${issue.damaged}): ${issue.detail}" }
                }
                val sections =
                    withContext(parseDispatcher) { bundled.sections.withDownloaded(downloaded?.entries.orEmpty()) }
                publish(bundled, sections, downloaded?.issues.orEmpty())
            }
        }
    }

    /** Reads the downloaded books again, for one that could not be read the last time. */
    fun retry() {
        attempts.update { it + 1 }
    }

    fun select(key: TafsirSectionKey) {
        val loaded = mutableState.value as? TafsirUiState.Loaded ?: return
        if (loaded.sections.none { it.key == key }) return
        picked = true
        mutableState.value = loaded.copy(selected = key)
        session.lastTafsirSection.value = key
    }

    private fun publish(
        bundled: Bundled,
        sections: List<TafsirSection>,
        issues: List<TafsirIssue>,
    ) {
        if (sections.isEmpty()) {
            mutableState.value = TafsirUiState.Unavailable
            return
        }

        fun TafsirSectionKey.orNullIfMissing() = takeIf { key -> sections.any { it.key == key } }
        // A deleted book takes its tab with it; the remembered section, else the first one, replaces it.
        val current = (mutableState.value as? TafsirUiState.Loaded)?.selected?.takeIf { picked }
        val selected =
            current?.orNullIfMissing()
                ?: session.lastTafsirSection.value?.orNullIfMissing()
                ?: sections.first().key
        mutableState.value =
            TafsirUiState.Loaded(bundled.ayahText, sections, selected, issues)
    }

    /**
     * What the data pack holds for the ayah, its sections without the downloaded books; read and parsed once, as it
     * does not change while the screen is open.
     */
    private class Bundled(
        val ayahText: String?,
        val sections: List<TafsirSection>,
    )
}
