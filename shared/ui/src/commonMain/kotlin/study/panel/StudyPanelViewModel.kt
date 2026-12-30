package com.haithamassoli.aywabayan.ui.study.panel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import com.haithamassoli.aywabayan.core.study.TafsirShelves
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.study.StudyPanelSheet
import com.haithamassoli.aywabayan.ui.study.StudySession
import com.haithamassoli.aywabayan.ui.study.present
import com.haithamassoli.aywabayan.ui.study.rememberSheetViewModelStoreOwner
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * State of [StudyPanelSheet], opened on a long-pressed word of a page: the Surah app's study panel with its four
 * segments (الكلمة، الآية، الصفحة، علوم السورة). The arrows step through the unit of the open segment. Each panel
 * opens on الكلمة, or on [open] from the card of a surah; the tabs picked last are remembered for the session
 * ([StudySession]).
 *
 * Owns the [player] of the word's recitation and releases it when the panel closes (the sheet scopes this view
 * model to itself, see [rememberSheetViewModelStoreOwner]).
 *
 * @param textDispatcher where the texts of an ayah are searched for what the panel can offer: off the main thread, as a
 *   tafsir runs to 170k characters.
 */
internal class StudyPanelViewModel(
    start: StudyFocus,
    private val studyRepository: StudyRepository,
    private val downloadedTafsirRepository: DownloadedTafsirRepository,
    private val mushafRepository: MushafRepository,
    private val player: WordAudioPlayer,
    private val session: StudySession,
    logger: Logger,
    private val textDispatcher: CoroutineDispatcher = Dispatchers.Default,
    open: StudySegment = StudySegment.WORD,
) : ViewModel(),
    StudyPanelActions {
    private val log = logger.withTag("StudyPanel")
    private val content = MutableStateFlow(StudyPanelContent(start))

    /** Kept by this panel only, unlike the tabs: the next long-pressed word opens on الكلمة again. */
    private val open = MutableStateFlow(OpenSegment(open))
    private var ayahJob: Job? = null
    private var pageJob: Job? = null
    private var surahJob: Job? = null
    private var moveJob: Job? = null
    private var pageLookupJob: Job? = null

    val state: StateFlow<StudyPanelUiState> =
        combine(content, session.panelChoices, this.open, ::studyPanelUiState)
            .stateIn(
                viewModelScope,
                SharingStarted.Eagerly,
                studyPanelUiState(content.value, session.panelChoices.value, this.open.value),
            )

    val playback: StateFlow<PlaybackState> get() = player.state

    init {
        loadAyah(start.ayah)
        loadPage(start.page)
        loadSurah(start.ayah.surah)
    }

    override fun show(place: StudyPlace) {
        // A tab that shows only because this word or ayah lacks the remembered one is not a choice of the reader.
        if (place != state.value.placeIn(place.segment)) choose(place.tab)
        open.value = OpenSegment(place.segment)
    }

    override fun arrive(place: StudyPlace) {
        val from = open.value
        when {
            place.segment == from.segment && from.entered == null -> {
                show(place)
            }

            // The tabs of the segment are not there yet, or it has none.
            place.tab == null -> {
                val end = if (place.segment > from.segment) SegmentEnd.FIRST else SegmentEnd.LAST
                if (place.segment != from.segment) open.value = OpenSegment(place.segment, entered = end)
            }

            // What a swipe came to is a choice, also when it shows already.
            else -> {
                choose(place.tab)
                open.value = OpenSegment(place.segment)
            }
        }
    }

    override fun selectTafsirBook(book: Int) = choose { it.copy(tafsirBook = book) }

    override fun selectIrabSource(source: IrabSource) = choose { it.copy(irabSource = source) }

    override fun selectAyahCountBook(book: AyahCountBook) = choose { it.copy(ayahCountBook = book) }

    /** Plays the word, or stops it when it is playing. Does nothing until the word has loaded. */
    override fun togglePlayback() {
        val word = state.value.word as? Loadable.Ready ?: return
        player.toggle(word.value.study.audioUrl)
    }

    /**
     * The panel's sheet has turned to the actions of the ayah shown: the word's recitation stops, and a step still
     * reading where it goes (the last word of the previous ayah) is dropped, so the ayah cannot change under the
     * actions, where a bookmark or a note would land on it.
     */
    fun leavePanel() {
        moveJob?.cancel()
        stopPlayback()
    }

    /** Steps back by one unit of the open segment: word, ayah, page or surah. */
    override fun goBack() = step(forward = false)

    /** Steps forward by one unit of the open segment. */
    override fun goForward() = step(forward = true)

    private fun step(forward: Boolean) {
        // A move still waiting for the pack (the words of the previous ayah, the page of an ayah) is outdated now.
        moveJob?.cancel()
        pageLookupJob?.cancel()
        val current = content.value
        val focus = current.focus
        when (state.value.segment) {
            StudySegment.WORD -> {
                stepWord(current, forward)
            }

            StudySegment.AYAH -> {
                (if (forward) focus.ayah.next() else focus.ayah.previous())?.let { focusAyah(it, word = 1) }
            }

            StudySegment.PAGE -> {
                val page = focus.page + if (forward) 1 else -1
                if (Mushaf.isValidPage(page)) {
                    content.update { it.copy(focus = it.focus.copy(page = page), steps = it.steps + 1) }
                    loadPage(page)
                }
            }

            StudySegment.SURAH -> {
                val surah = focus.ayah.surah + if (forward) 1 else -1
                if (surah in 1..TOTAL_SURAHS) focusAyah(AyahKey(surah, 1), word = 1)
            }
        }
    }

    private fun stepWord(
        current: StudyPanelContent,
        forward: Boolean,
    ) {
        val focus = current.focus
        val words = (current.ayahWords as? Loadable.Ready)?.value ?: return
        val target = focus.word.word + if (forward) 1 else -1
        when {
            target in 1..words.size -> {
                setWord(WordRef(focus.ayah, target))
            }

            forward -> {
                focus.ayah.next()?.let { focusAyah(it, word = 1) }
            }

            else -> {
                val previous = focus.ayah.previous() ?: return
                // The last word of the previous ayah: its word count is only known once its words are read.
                moveJob =
                    viewModelScope.launch {
                        val count = log.loadOrNull("words of $previous") { studyRepository.wordsOf(previous) }?.size
                        focusAyah(previous, word = count?.takeIf { it > 0 } ?: 1)
                    }
            }
        }
    }

    /** Moves within the current ayah: nothing has to be read again. */
    private fun setWord(word: WordRef) {
        stopPlayback()
        content.update { it.copy(focus = it.focus.copy(word = word), steps = it.steps + 1) }
    }

    /** Moves to [word] of [ayah], reading the ayah, its page and (when it changes) its surah. */
    private fun focusAyah(
        ayah: AyahKey,
        word: Int,
    ) {
        stopPlayback()
        val previous = content.value.focus
        content.update { it.copy(focus = it.focus.copy(word = WordRef(ayah, word)), steps = it.steps + 1) }
        loadAyah(ayah)
        if (ayah.surah != previous.ayah.surah) loadSurah(ayah.surah)
        pageLookupJob?.cancel()
        pageLookupJob =
            viewModelScope.launch {
                val page = log.loadOrNull("page of $ayah") { mushafRepository.pageOf(ayah) } ?: return@launch
                if (page != content.value.focus.page) {
                    content.update { it.copy(focus = it.focus.copy(page = page)) }
                    loadPage(page)
                }
            }
    }

    private fun loadAyah(ayah: AyahKey) {
        ayahJob?.cancel()
        content.update { it.copy(ayahWords = Loadable.Loading, ayah = Loadable.Loading) }
        ayahJob =
            viewModelScope.launch {
                val words = async { log.loadOrNull("words of $ayah") { studyRepository.wordsOf(ayah) } }
                // On their own, for الكلمة, which the panel opens on: the tafsirs take longer to read.
                launch {
                    val read = words.await()
                    content.update { it.copy(ayahWords = read?.ifEmpty { null }.toLoadable()) }
                }
                val study = async { log.loadOrNull("study of $ayah") { studyRepository.ayah(ayah) } }
                val tafsirs = async { log.loadOrNull("tafsirs of $ayah") { studyRepository.tafsirs(ayah) } }
                // With the pack's, so the tabs and the books of التفسير do not change under the reader's finger.
                val downloaded = async { downloadedTafsirs(ayah) }
                val read = tafsirs.await().orEmpty() + downloaded.await()
                val ayahStudy = study.await()
                val ayahWords = words.await().orEmpty()
                val ready =
                    withContext(textDispatcher) {
                        val present = read.filter { it.text.present() != null }
                        AyahContent(ayah, ayahStudy, ayahWords, TafsirShelves.sorted(present) { it.book.slug })
                    }
                content.update { it.copy(ayah = Loadable.Ready(ready)) }
            }
    }

    /** What the downloaded books hold for [ayah]; one that cannot be read is left out, as the tafsir screen reports it. */
    private suspend fun downloadedTafsirs(ayah: AyahKey): List<TafsirEntry> {
        val read =
            log.loadOrNull("downloaded tafsirs of $ayah") { downloadedTafsirRepository.downloadedTafsirs(ayah) }
        read?.issues?.forEach { log.w { "${it.book.slug} not read for $ayah: ${it.detail}" } }
        return read?.entries.orEmpty()
    }

    private fun loadPage(page: Int) {
        pageJob?.cancel()
        content.update { it.copy(page = Loadable.Loading) }
        pageJob =
            viewModelScope.launch {
                val benefits = log.loadOrNull("benefits of page $page") { studyRepository.pageBenefits(page) }
                content.update { it.copy(page = benefits?.ifEmpty { null }.toLoadable()) }
            }
    }

    private fun loadSurah(surah: Int) {
        surahJob?.cancel()
        content.update { it.copy(surah = Loadable.Loading) }
        surahJob =
            viewModelScope.launch {
                val study = log.loadOrNull("surah $surah") { studyRepository.surah(surah) }
                content.update { it.copy(surah = study.toLoadable()) }
            }
    }

    private fun choose(tab: StudyTab?) =
        when (tab) {
            is WordTab -> choose { it.copy(wordTab = tab) }
            is AyahTab -> choose { it.copy(ayahTab = tab) }
            is SurahTab -> choose { it.copy(surahTab = tab) }
            null -> Unit
        }

    private fun choose(change: (StudyPanelChoices) -> StudyPanelChoices) {
        session.panelChoices.update(change)
    }

    private fun stopPlayback() {
        val word = state.value.word as? Loadable.Ready
        if (player.state.value.active && word != null) player.toggle(word.value.study.audioUrl)
    }

    override fun onCleared() {
        player.release()
    }
}
