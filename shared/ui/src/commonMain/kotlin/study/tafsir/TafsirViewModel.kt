package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirTexts
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.data.study.TafsirIssue
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.study.StudyDocument
import com.haithamassoli.aywabayan.ui.study.StudySession
import com.haithamassoli.aywabayan.ui.study.TafsirScreen
import com.haithamassoli.aywabayan.ui.study.studyDocument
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
        /** The [TafsirSource.id] of the selected section. */
        val selected: String,
        /** Downloaded books that could not be read for this ayah; their tabs are missing. */
        val issues: List<TafsirIssue> = emptyList(),
        /** The selected section's text parsed; `null` while it is being parsed, and when the section has no text. */
        val document: StudyDocument? = null,
        /**
         * The source the screen was opened on (a saved mark's) when it is not on the device: a downloaded book
         * deleted since. The screen says so rather than show another book as if it were that one.
         */
        val missingSource: String? = null,
    ) : TafsirUiState {
        val selectedSection: TafsirSection get() = sections.first { it.source.id == selected }
    }
}

/**
 * State of [TafsirScreen] for one [ayah]: all tafsir books plus the ayah's i'rab and occasions of revelation.
 * Opens on the [requested] source (a [TafsirSource.id], from a saved mark), else on the section picked last in this
 * session ([StudySession]), else on المختصر. A requested downloaded book is waited for: the screen stays on its
 * spinner until the downloaded books are read, rather than open on another tab and jump.
 *
 * The bundled books are read once and shown as soon as they are ready. The downloaded ones are read again each
 * time a book is installed or deleted, because the management screen is pushed on top of this screen's
 * navigation entry: coming back keeps this view model, and it has to pick up the change itself. Download
 * progress does not reload anything, which is why this follows [DownloadedTafsirRepository.onDevice] and not
 * [DownloadedTafsirRepository.tafsirs]. A book that could not be read is named on the screen, with [retry] for
 * a failure that may pass: nothing else would read it again while the set of books stays the same.
 *
 * Only the selected section's text is parsed ([TafsirUiState.Loaded.document]), when it is first selected, and it is
 * kept for a return to its tab. Parsing every section up front would hold the screen on its spinner until every book
 * of the ayah (up to 400k characters for one ayah) was parsed, though the reader mostly looks at one short tab.
 *
 * @param parseDispatcher where the texts are parsed: off the main thread, as one book runs to 170k characters.
 */
internal class TafsirViewModel(
    private val ayah: AyahKey,
    private val requested: String?,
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

    /** The texts parsed so far, by the source of their tab. Touched on the main thread only, like [mutableState]. */
    private val documents = mutableMapOf<String, Parsed>()

    /** The tabs whose text is being parsed, so that a reload or a second tap does not parse it twice. */
    private val parsing = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            val books = async { log.loadOrNull("tafsir books") { studyRepository.tafsirBooks() } }
            val entries = async { log.loadOrNull("tafsirs of $ayah") { studyRepository.tafsirs(ayah) } }
            val study = async { log.loadOrNull("study of $ayah") { studyRepository.ayah(ayah) } }
            val bundled = Bundled(books.await().orEmpty(), entries.await().orEmpty(), study.await())
            publish(bundled, DownloadedTafsirTexts(entries = emptyList()), downloadedRead = false)
            // collectLatest cancels a reload still running when the installed set changes again: it would
            // publish a stale set of books.
            combine(downloadedTafsirRepository.onDevice, attempts) { _, _ -> }.collectLatest {
                val downloaded =
                    log.loadOrNull("downloaded tafsirs of $ayah") { downloadedTafsirRepository.downloadedTafsirs(ayah) }
                downloaded?.issues?.forEach { issue ->
                    log.w { "${issue.book.slug} not read for $ayah (damaged: ${issue.damaged}): ${issue.detail}" }
                }
                publish(
                    bundled,
                    downloaded ?: DownloadedTafsirTexts(entries = emptyList()),
                    downloadedRead = true,
                    downloadedKnown = downloaded != null,
                )
            }
        }
    }

    /** Reads the downloaded books again, for one that could not be read the last time. */
    fun retry() {
        attempts.update { it + 1 }
    }

    /** Shows the section of the source [id]. */
    fun select(id: String) {
        val loaded = mutableState.value as? TafsirUiState.Loaded ?: return
        if (loaded.sections.none { it.source.id == id }) return
        picked = true
        mutableState.value = loaded.copy(selected = id, document = null, missingSource = null).withDocument()
        session.lastTafsirSection.value = id
        parseSelected()
    }

    private fun publish(
        bundled: Bundled,
        downloaded: DownloadedTafsirTexts,
        downloadedRead: Boolean,
        downloadedKnown: Boolean = false,
    ) {
        val sections = tafsirSections(bundled.books, bundled.entries, bundled.study, downloaded.entries)

        fun String.orNullIfMissing() = takeIf { id -> sections.any { it.source.id == id } }
        val requestedId = requested?.orNullIfMissing()
        // Until the downloaded books are read, a requested source the pack does not have may still be one of them.
        val awaited = requested != null && requestedId == null
        if (awaited && !downloadedRead && !picked) return
        if (sections.isEmpty()) {
            mutableState.value = TafsirUiState.Unavailable
            return
        }
        // A deleted book takes its tab with it; the remembered section, else the first one, replaces it.
        val current = (mutableState.value as? TafsirUiState.Loaded)?.selected?.takeIf { picked }
        val selected =
            current?.orNullIfMissing()
                ?: requestedId
                ?: session.lastTafsirSection.value?.orNullIfMissing()
                ?: sections.first().source.id
        val missing = requested?.takeIf { requestedId == null && !picked && downloadedKnown && isGone(it, downloaded) }
        mutableState.value =
            TafsirUiState
                .Loaded(bundled.study?.textUthmani, sections, selected, downloaded.issues, missingSource = missing)
                .withDocument()
        parseSelected()
    }

    /**
     * Whether the book [source] names is no longer on the device, so «تحميل» can bring it back. Only a downloadable
     * book can be: the pack's books and the i'rab and the occasions of revelation come with the app, and an installed
     * book that could not be read is one of the [downloaded] issues, with a card of its own.
     */
    private fun isGone(
        source: String,
        downloaded: DownloadedTafsirTexts,
    ): Boolean = DownloadableTafsirs.all.any { it.slug == source } && downloaded.issues.none { it.book.slug == source }

    /** [this] with the selected section's document when it is parsed already. */
    private fun TafsirUiState.Loaded.withDocument(): TafsirUiState.Loaded {
        val parsed = documents[selected]?.takeIf { it.text == selectedSection.text }
        return if (parsed == null) this else copy(document = parsed.document)
    }

    /**
     * Parses the selected section's text unless it is parsed already or being parsed, and shows it if its tab is still
     * selected by then. A parse is not cancelled when the reader moves to another tab: it is kept for a return.
     */
    private fun parseSelected() {
        val loaded = mutableState.value as? TafsirUiState.Loaded ?: return
        val id = loaded.selected
        val text = loaded.selectedSection.text
        if (text == null || loaded.document != null || !parsing.add(id)) return
        viewModelScope.launch {
            try {
                documents[id] = Parsed(text, withContext(parseDispatcher) { studyDocument(text, segmented = true) })
            } finally {
                parsing.remove(id)
            }
            val now = mutableState.value as? TafsirUiState.Loaded ?: return@launch
            if (now.selected != id || now.document != null) return@launch
            // A downloaded book reinstalled meanwhile may have changed its text; that one is parsed in turn.
            val updated = now.withDocument()
            if (updated.document != null) mutableState.value = updated else parseSelected()
        }
    }

    /** A section's [document] and the [text] it was parsed from, which a reinstalled book can change. */
    private class Parsed(
        val text: String,
        val document: StudyDocument,
    )

    /** What the data pack holds for the ayah; read once, as it does not change while the screen is open. */
    private class Bundled(
        val books: List<TafsirBook>,
        val entries: List<TafsirEntry>,
        val study: AyahStudy?,
    )
}
