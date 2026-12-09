package io.github.haithamassoli44.quran.ui.study.panel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.TOTAL_SURAHS
import io.github.haithamassoli44.quran.core.mushaf.Mushaf
import io.github.haithamassoli44.quran.core.mushaf.WordRef
import io.github.haithamassoli44.quran.core.study.AyahStudy
import io.github.haithamassoli44.quran.core.study.SurahStudy
import io.github.haithamassoli44.quran.core.study.TafsirBook
import io.github.haithamassoli44.quran.core.study.TafsirEntry
import io.github.haithamassoli44.quran.core.study.WordStudy
import io.github.haithamassoli44.quran.data.mushaf.MushafRepository
import io.github.haithamassoli44.quran.data.study.StudyRepository
import io.github.haithamassoli44.quran.ui.study.StudySession
import io.github.haithamassoli44.quran.ui.study.loadOrNull
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Content that is read from the pack: loading, missing (or unreadable), or there. */
internal sealed interface Loadable<out T> {
    data object Loading : Loadable<Nothing>

    data object Unavailable : Loadable<Nothing>

    data class Ready<T>(
        val value: T,
    ) : Loadable<T>
}

/** Where the panel is: the word studied (which fixes its ayah and surah) and the page whose benefits it shows. */
internal data class StudyFocus(
    val word: WordRef,
    val page: Int,
) {
    val ayah: AyahKey get() = word.ayah
}

internal data class WordPart(
    val study: WordStudy,
    /** Every word of the ayah, to show the word in its ayah. */
    val ayahWords: List<WordStudy>,
    val tabs: List<WordTab>,
    val selected: WordTab?,
)

internal data class AyahPart(
    val ayah: AyahKey,
    /** Uthmani text of the ayah; `null` when it could not be read. */
    val text: String?,
    val content: AyahContent,
    val tabs: List<AyahTab>,
    val selected: AyahTab?,
    /** The book shown in التفسير. */
    val tafsirBook: TafsirBook?,
    /** The source shown in الإعراب. */
    val irabSource: IrabSource?,
)

internal data class PagePart(
    val page: Int,
    val benefits: List<String>,
)

internal data class SurahPart(
    val study: SurahStudy,
    val tabs: List<SurahTab>,
    val selected: SurahTab?,
    val ayahCountBook: AyahCountBook?,
)

internal data class StudyPanelUiState(
    val segment: StudySegment,
    val focus: StudyFocus,
    val word: Loadable<WordPart>,
    val ayah: Loadable<AyahPart>,
    val page: Loadable<PagePart>,
    val surah: Loadable<SurahPart>,
    val canGoBack: Boolean,
    val canGoForward: Boolean,
)

/** What has been read for the current [focus]; combined with the reader's choices into [StudyPanelUiState]. */
internal data class StudyPanelContent(
    val focus: StudyFocus,
    val ayahWords: Loadable<List<WordStudy>> = Loadable.Loading,
    val ayah: Loadable<AyahRaw> = Loadable.Loading,
    val page: Loadable<List<String>> = Loadable.Loading,
    val surah: Loadable<SurahStudy> = Loadable.Loading,
)

/** The pack's answer for one ayah, before the words (read separately, as the word part needs them too). */
internal data class AyahRaw(
    val ayah: AyahKey,
    val study: AyahStudy?,
    val books: List<TafsirBook>,
    val tafsirs: List<TafsirEntry>,
)

/**
 * State of [StudyPanelSheet], opened on a long-pressed word of a page: the Surah app's study panel with its four
 * segments (الكلمة، الآية، الصفحة، علوم السورة). The arrows step through the unit of the open segment, and the
 * segment and tabs picked last are remembered for the session ([StudySession]).
 *
 * Owns the [player] of the word's recitation and releases it when the panel closes (the sheet scopes this view
 * model to itself, see [rememberSheetViewModelStoreOwner]).
 */
internal class StudyPanelViewModel(
    start: StudyFocus,
    private val studyRepository: StudyRepository,
    private val mushafRepository: MushafRepository,
    private val player: WordAudioPlayer,
    private val session: StudySession,
    logger: Logger,
) : ViewModel(),
    StudyPanelActions {
    private val log = logger.withTag("StudyPanel")
    private val content = MutableStateFlow(StudyPanelContent(start))
    private val ayahJobs = mutableListOf<Job>()
    private var pageJob: Job? = null
    private var surahJob: Job? = null
    private var moveJob: Job? = null
    private var pageLookupJob: Job? = null

    val state: StateFlow<StudyPanelUiState> =
        combine(content, session.panelChoices, ::studyPanelUiState)
            .stateIn(
                viewModelScope,
                SharingStarted.Eagerly,
                studyPanelUiState(content.value, session.panelChoices.value),
            )

    val playback: StateFlow<PlaybackState> get() = player.state

    init {
        loadAyah(start.ayah)
        loadPage(start.page)
        loadSurah(start.ayah.surah)
    }

    override fun selectSegment(segment: StudySegment) = choose { it.copy(segment = segment) }

    override fun selectWordTab(tab: WordTab) = choose { it.copy(wordTab = tab) }

    override fun selectAyahTab(tab: AyahTab) = choose { it.copy(ayahTab = tab) }

    override fun selectTafsirBook(book: Int) = choose { it.copy(tafsirBook = book) }

    override fun selectIrabSource(source: IrabSource) = choose { it.copy(irabSource = source) }

    override fun selectSurahTab(tab: SurahTab) = choose { it.copy(surahTab = tab) }

    override fun selectAyahCountBook(book: AyahCountBook) = choose { it.copy(ayahCountBook = book) }

    /** Plays the word, or stops it when it is playing. Does nothing until the word has loaded. */
    override fun togglePlayback() {
        val word = state.value.word as? Loadable.Ready ?: return
        player.toggle(word.value.study.audioUrl)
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
                    content.update { it.copy(focus = it.focus.copy(page = page)) }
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
                moveJob?.cancel()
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
        content.update { it.copy(focus = it.focus.copy(word = word)) }
    }

    /** Moves to [word] of [ayah], reading the ayah, its page and (when it changes) its surah. */
    private fun focusAyah(
        ayah: AyahKey,
        word: Int,
    ) {
        stopPlayback()
        val previous = content.value.focus
        content.update { it.copy(focus = it.focus.copy(word = WordRef(ayah, word))) }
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
        ayahJobs.forEach { it.cancel() }
        ayahJobs.clear()
        content.update { it.copy(ayahWords = Loadable.Loading, ayah = Loadable.Loading) }
        ayahJobs +=
            viewModelScope.launch {
                val words = log.loadOrNull("words of $ayah") { studyRepository.wordsOf(ayah) }
                content.update { it.copy(ayahWords = words.toLoadable { list -> list.isNotEmpty() }) }
            }
        ayahJobs +=
            viewModelScope.launch {
                val study = async { log.loadOrNull("study of $ayah") { studyRepository.ayah(ayah) } }
                val books = async { log.loadOrNull("tafsir books") { studyRepository.tafsirBooks() } }
                val tafsirs = async { log.loadOrNull("tafsirs of $ayah") { studyRepository.tafsirs(ayah) } }
                val raw = AyahRaw(ayah, study.await(), books.await().orEmpty(), tafsirs.await().orEmpty())
                // Whether there is anything to show is decided with the words, in [ayahPart].
                content.update { it.copy(ayah = Loadable.Ready(raw)) }
            }
    }

    private fun loadPage(page: Int) {
        pageJob?.cancel()
        content.update { it.copy(page = Loadable.Loading) }
        pageJob =
            viewModelScope.launch {
                val benefits = log.loadOrNull("benefits of page $page") { studyRepository.pageBenefits(page) }
                content.update { it.copy(page = benefits.toLoadable { list -> list.isNotEmpty() }) }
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

    private fun choose(change: (StudyPanelChoices) -> StudyPanelChoices) {
        session.panelChoices.update(change)
    }

    private fun stopPlayback() {
        val playing = player.state.value == PlaybackState.LOADING || player.state.value == PlaybackState.PLAYING
        val word = state.value.word as? Loadable.Ready
        if (playing && word != null) player.toggle(word.value.study.audioUrl)
    }

    override fun onCleared() {
        player.release()
    }
}

private fun <T : Any> T?.toLoadable(isPresent: (T) -> Boolean = { true }): Loadable<T> =
    if (this != null && isPresent(this)) Loadable.Ready(this) else Loadable.Unavailable

/** The panel's state from what has been read and what the reader picked; tab choices fall back per item. */
internal fun studyPanelUiState(
    content: StudyPanelContent,
    choices: StudyPanelChoices,
): StudyPanelUiState {
    val focus = content.focus
    return StudyPanelUiState(
        segment = choices.segment,
        focus = focus,
        word = content.ayahWords.wordPart(focus.word, choices),
        ayah = content.ayah.ayahPart(content.ayahWords, choices),
        page =
            when (val page = content.page) {
                Loadable.Loading -> Loadable.Loading
                Loadable.Unavailable -> Loadable.Unavailable
                is Loadable.Ready -> Loadable.Ready(PagePart(focus.page, page.value))
            },
        surah = content.surah.surahPart(choices),
        canGoBack = canStep(choices.segment, focus, content.ayahWords, forward = false),
        canGoForward = canStep(choices.segment, focus, content.ayahWords, forward = true),
    )
}

private fun Loadable<List<WordStudy>>.wordPart(
    ref: WordRef,
    choices: StudyPanelChoices,
): Loadable<WordPart> =
    when (this) {
        Loadable.Loading -> {
            Loadable.Loading
        }

        Loadable.Unavailable -> {
            Loadable.Unavailable
        }

        is Loadable.Ready -> {
            val study = value.firstOrNull { it.ref == ref }
            if (study == null) {
                Loadable.Unavailable
            } else {
                val tabs = study.availableTabs()
                Loadable.Ready(WordPart(study, value, tabs, pick(choices.wordTab, tabs)))
            }
        }
    }

private fun Loadable<AyahRaw>.ayahPart(
    words: Loadable<List<WordStudy>>,
    choices: StudyPanelChoices,
): Loadable<AyahPart> {
    // Wait for the words too, so the tab row does not change shape once they arrive.
    if (this == Loadable.Loading || words == Loadable.Loading) return Loadable.Loading
    val raw = (this as? Loadable.Ready)?.value ?: return Loadable.Unavailable
    val ayahContent = AyahContent(raw.study, (words as? Loadable.Ready)?.value.orEmpty(), raw.books, raw.tafsirs)
    val tabs = ayahContent.availableTabs()
    if (tabs.isEmpty() && raw.study == null) return Loadable.Unavailable
    val books = ayahContent.tafsirBooks.filter { ayahContent.tafsirText(it.id) != null }
    return Loadable.Ready(
        AyahPart(
            ayah = raw.ayah,
            text = raw.study?.textUthmani,
            content = ayahContent,
            tabs = tabs,
            selected = pick(choices.ayahTab, tabs),
            tafsirBook = books.firstOrNull { it.id == choices.tafsirBook } ?: books.firstOrNull(),
            irabSource = pick(choices.irabSource, ayahContent.irabSources),
        ),
    )
}

private fun Loadable<SurahStudy>.surahPart(choices: StudyPanelChoices): Loadable<SurahPart> =
    when (this) {
        Loadable.Loading -> {
            Loadable.Loading
        }

        Loadable.Unavailable -> {
            Loadable.Unavailable
        }

        is Loadable.Ready -> {
            val tabs = value.availableTabs()
            Loadable.Ready(
                SurahPart(
                    value,
                    tabs,
                    pick(choices.surahTab, tabs),
                    pick(choices.ayahCountBook, value.ayahCountBooks()),
                ),
            )
        }
    }

/** Whether the arrows can move in [segment]; they stop at the first and last word, ayah, page and surah. */
private fun canStep(
    segment: StudySegment,
    focus: StudyFocus,
    words: Loadable<List<WordStudy>>,
    forward: Boolean,
): Boolean =
    when (segment) {
        StudySegment.WORD -> {
            val count = (words as? Loadable.Ready)?.value?.size
            when {
                count == null -> false
                forward -> focus.word.word < count || focus.ayah.next() != null
                else -> focus.word.word > 1 || focus.ayah.previous() != null
            }
        }

        StudySegment.AYAH -> {
            (if (forward) focus.ayah.next() else focus.ayah.previous()) != null
        }

        StudySegment.PAGE -> {
            Mushaf.isValidPage(focus.page + if (forward) 1 else -1)
        }

        StudySegment.SURAH -> {
            (focus.ayah.surah + if (forward) 1 else -1) in 1..TOTAL_SURAHS
        }
    }
