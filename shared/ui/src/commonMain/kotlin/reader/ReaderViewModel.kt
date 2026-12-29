package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkRepository
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import com.haithamassoli.aywabayan.data.history.ReadingHistoryRepository
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.data.saved.SavedAyahRepository
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.data.settings.PageMode
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.data.settings.TajweedFocus
import com.haithamassoli.aywabayan.data.settings.setMemorization
import com.haithamassoli.aywabayan.ui.bookmarks.colorByAyah
import com.haithamassoli.aywabayan.ui.designsystem.attempt
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGuide
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import com.haithamassoli.aywabayan.ui.reader.rendering.SavedMark
import com.haithamassoli.aywabayan.ui.reader.rendering.savedMarks
import com.haithamassoli.aywabayan.ui.similar.SimilarTables
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/** The long-pressed target on [page], highlighted while its sheet is open. */
@Immutable
internal data class PageSelection(
    val page: Int,
    val hit: PageHit,
)

/**
 * State of the mushaf reader.
 *
 * The page on screen belongs to the pager; the view model only learns of it through [onPageSettled] and
 * remembers it as the last read page, debounced so that a fast series of swipes writes once. The same pages,
 * with the jumps reported through [onJump], make up the reading history ([ReadingSessionTracker]).
 *
 * The reader is only shown once the data pack is ready (the app-level `PackGate` waits for it), so the pages
 * can be read right away.
 *
 * TooManyFunctions is suppressed: the reader's one screen calls each of them, over state they share (what is
 * highlighted or selected, the bars, the mode).
 */
@Suppress("TooManyFunctions")
internal class ReaderViewModel(
    private val mushaf: MushafRepository,
    bookmarks: BookmarkRepository,
    saved: SavedAyahRepository,
    private val settings: SettingsRepository,
    history: ReadingHistoryRepository,
    hifz: HifzRepository,
    similar: SimilarTables,
    private val logger: Logger,
    /** The pages of the mushaf with their header text, for the pager. */
    val pages: ReaderPages = ReaderPages(mushaf, logger),
    private val openPage: OpenPage = OpenPage(),
) : ViewModel() {
    private val sessions = ReadingSessionTracker(history)
    private val mutableStartPage = MutableStateFlow<Int?>(null)

    /** The page to open the pager on; `null` until the last read page has been read from storage. */
    val startPage: StateFlow<Int?> = mutableStartPage.asStateFlow()

    /** The bookmarked ayahs and their colours: the page highlights them and badges their markers. */
    val bookmarkColors: StateFlow<Map<AyahKey, BookmarkColor>> =
        bookmarks.bookmarks
            .map { list -> list.colorByAyah() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = emptyMap())

    /**
     * The favorites and noted ayahs: the page tints them and badges their markers. Held here, started eagerly like
     * [bookmarkColors], so a page that enters composition draws its marks in its first frame instead of fading
     * them in once the query returns.
     */
    val savedMarks: StateFlow<Map<AyahKey, SavedMark>> =
        saved
            .ayahMarks()
            .map(::savedMarks)
            .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = emptyMap())

    /** Shade alternating topic sections. */
    val topicSections: StateFlow<Boolean> =
        settings.topicSections.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = false)

    /** Underline the words that tell an ayah from those like it. */
    val similarMarks: StateFlow<Boolean> =
        settings.similarMarks.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = false)

    /** Also where the reader memorized none of it. */
    val similarEverywhere: StateFlow<Boolean> =
        settings.similarEverywhere.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = false)

    val volumeButtons = settings.volumeButtons.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = true)

    val verticalScroll = settings.verticalScroll.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = false)

    val compactSpread = settings.compactSpread.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = false)

    val keepAwake = settings.keepAwake.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = true)

    val doNotDisturb = settings.doNotDisturb.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = false)

    private val mutableBarsVisible = MutableStateFlow(true)

    /** Whether the top and bottom bars (and the system bars) are shown. */
    val barsVisible: StateFlow<Boolean> = mutableBarsVisible.asStateFlow()

    private val mutableSelection = MutableStateFlow<PageSelection?>(null)
    val selection: StateFlow<PageSelection?> = mutableSelection.asStateFlow()

    private val mutableFoundAyah = MutableStateFlow<PageSelection?>(null)

    /**
     * The ayah a search result opened, or the ayahs of a link, highlighted on its page so the eye finds it among
     * fifteen lines, until the reader taps the page, long-presses or turns to another page.
     */
    val foundAyah: StateFlow<PageSelection?> = mutableFoundAyah.asStateFlow()

    /** The tip that teaches a long press on a word and a tap on an ayah number ([StudyTip]). */
    val studyTip = StudyTipState(settings, viewModelScope, logger)

    private val mutablePageGuide = MutableStateFlow<PageGuide?>(null)

    /** The surahs and juz of every page, for the page slider's preview; `null` until the indexes are read. */
    val pageGuide: StateFlow<PageGuide?> = mutablePageGuide.asStateFlow()

    private val mutablePageMode = MutableStateFlow(PageMode.READING)
    val pageMode: StateFlow<PageMode> = mutablePageMode.asStateFlow()

    private val mutableTajweedFocus = MutableStateFlow(TajweedFocus.ALL)

    /** The rule the tajweed mushaf colours alone. */
    val tajweedFocus: StateFlow<TajweedFocus> = mutableTajweedFocus.asStateFlow()

    /** Memorization left open by the last session, which the reader opens in again. */
    val openPractice = OpenPractice(settings, viewModelScope, logger)

    private val settledPage = MutableStateFlow<Int?>(null)

    /** The page on screen while «استمع وردّد» leads there and back, which is not the place of the reader. */
    private var visited: Int? = null

    /** Kept in memory so page turns see the latest mark even while its write is pending. */
    private var practiceOptions = MemorizationPreferences()

    /** The reader's own writes on their way to the store. */
    private val practiceWrites = MutableStateFlow(0)
    private val mutablePracticeChanges =
        MutableSharedFlow<MemorizationPreferences>(
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )

    /**
     * Preferences changed outside the reader (the settings screen, another device). The reader's own writes are not
     * echoed, and what the store sends late does not undo a fresh mark ([followPractice]).
     */
    val practiceChanges: SharedFlow<MemorizationPreferences> = mutablePracticeChanges.asSharedFlow()

    private fun savePractice(value: MemorizationPreferences) {
        val before = practiceOptions
        practiceOptions = value
        practiceWrites.value++
        viewModelScope.launch {
            try {
                logger.attempt("save memorization preferences") { settings.setMemorization(value, before) }
            } finally {
                practiceWrites.value--
            }
        }
    }

    /**
     * Takes in what changes in the store. A value it sends may be older than the latest mark, also when that mark is
     * written by the time the value arrives: the store works on other threads. So one that differs from what the
     * reader has only says to ask again, which [settledPractice] does.
     */
    private suspend fun followPractice() =
        settings.memorization.collectLatest { sent ->
            // The consent to listen with the phone locked is never the reader's own write: taking it back waits for none.
            adoptPractice(practiceOptions.copy(backgroundListening = sent.backgroundListening))
            if (sent != practiceOptions) adoptPractice(settledPractice())
        }

    /** What the store holds with every write of the reader's in it: none was pending or began while it was asked. */
    private suspend fun settledPractice(): MemorizationPreferences {
        while (true) {
            practiceWrites.first { it == 0 }
            val latest = practiceOptions
            val stored = settings.memorization.first()
            if (practiceOptions === latest) return stored
        }
    }

    private fun adoptPractice(value: MemorizationPreferences) {
        if (value == practiceOptions) return
        practiceOptions = value
        mutablePracticeChanges.tryEmit(value)
    }

    /** The comparisons kept for review, which the reader also opens and keeps outside the memorization. */
    internal val comparisons =
        SavedComparisons(settings.memorization.map { it.comparisons }.distinctUntilChanged()) { id, note ->
            savePractice(practiceOptions.withComparison(id, note))
        }

    /** The exercise on screen, which outlives a visit to the settings. */
    val practiceSessions = PracticeSessions({ practiceOptions }, ::stayOnVisited, ::savePractice)

    /** Records what a finished take covered in «حفظي». */
    internal val takeResults = TakeResults(mushaf, hifz, similar::load, viewModelScope, logger)

    /**
     * Whether the reader has seen the explanation of the download and the privacy, which the memorization's take and
     * the reader's [VoiceFollow] share: the same model, the same microphone. Once seen it is saved.
     */
    var recitationIntroduced: Boolean
        get() = practiceOptions.recitationIntroduced
        set(seen) {
            if (seen != recitationIntroduced) savePractice(practiceOptions.copy(recitationIntroduced = seen))
        }

    private var autoHide: Job? = null

    init {
        viewModelScope.launch {
            mutablePageMode.value = logger.loadOrNull("the page mode") { settings.pageMode.first() } ?: PageMode.READING
            mutableTajweedFocus.value =
                logger.loadOrNull("the tajweed focus") { settings.tajweedFocus.first() } ?: TajweedFocus.ALL
            // Before the start page: the reader waits for that page, so it starts in the right mode.
            openPractice.load()
            practiceOptions = logger.loadOrNull("memorization preferences") { settings.memorization.first() }
                ?: MemorizationPreferences()
            mutableStartPage.value = settings.lastPage.first()?.takeIf(Mushaf::isValidPage) ?: 1
            logger.attempt("follow memorization preferences") { followPractice() }
        }
        // Without the indexes the slider names pages only.
        viewModelScope.launch {
            mutablePageGuide.value =
                logger.loadOrNull("the indexes for the page slider") { PageGuide(mushaf.surahs(), mushaf.juzs()) }
        }
        viewModelScope.launch { recordPages() }
        // Like Ayah: the bars greet the reader when the first page appears, then get out of the way of the page.
        // Until the reader has hidden them once, they stay: a second is too short to learn what they offer.
        autoHide =
            viewModelScope.launch {
                startPage.filterNotNull().first()
                if (logger.loadOrNull("the bars introduction") { settings.barsIntroduced.first() } == false) {
                    return@launch
                }
                delay(BARS_AUTO_HIDE_DELAY)
                mutableBarsVisible.value = false
            }
    }

    /** The pager came to rest on [page]. */
    fun onPageSettled(page: Int) {
        if (!Mushaf.isValidPage(page)) return
        visited = page.takeIf { practiceSessions.listen.visiting }
        if (visited == null) rest(page)
        if (mutableFoundAyah.value?.page != page) mutableFoundAyah.value = null
    }

    /**
     * The reader is about to jump to [page] from the index, a bookmark or the page slider, rather than turn
     * to it: the reading history starts a new session there.
     */
    fun onJump(page: Int) {
        if (Mushaf.isValidPage(page) && !practiceSessions.listen.visiting) sessions.onJump(page)
    }

    /** The listening ended on the page it led to: the reader goes on from there, as after a jump. */
    private fun stayOnVisited() {
        val page = visited ?: return
        visited = null
        onJump(page)
        rest(page)
    }

    private fun rest(page: Int) {
        settledPage.value = page
        openPage.show(page)
    }

    /** The mode the reader chose, while the one on screen came with a link ([lendPageMode]). */
    private var ownMode: PageMode? = null

    /**
     * Shows [mode] because a link asks for it, for this visit only: who shared the link does not choose how the reader
     * opens the app next time. A link that asks for none (`null`) opens in the mode the reader chose.
     */
    fun lendPageMode(mode: PageMode?) {
        val own = ownMode ?: mutablePageMode.value
        val shown = mode ?: own
        ownMode = own.takeIf { it != shown }
        mutablePageMode.value = shown
    }

    fun setPageMode(mode: PageMode) {
        if (mutablePageMode.value == mode && ownMode == null) return
        ownMode = null
        mutablePageMode.value = mode
        autoHide?.cancel()
        mutableBarsVisible.value = true
        viewModelScope.launch { logger.attempt("save the page mode") { settings.setPageMode(mode) } }
    }

    fun setTajweedFocus(focus: TajweedFocus) {
        if (mutableTajweedFocus.value == focus) return
        mutableTajweedFocus.value = focus
        viewModelScope.launch { logger.attempt("save the tajweed focus") { settings.setTajweedFocus(focus) } }
    }

    fun toggleBars() {
        autoHide?.cancel()
        mutableFoundAyah.value = null
        mutableBarsVisible.value = !mutableBarsVisible.value
        if (!mutableBarsVisible.value) {
            viewModelScope.launch { logger.attempt("remember the bars introduction") { settings.introduceBars() } }
        }
    }

    /** Shows or hides the bars, or the memorization's controls, until the reader or the mode asks otherwise. */
    fun setBarsVisible(visible: Boolean) {
        autoHide?.cancel()
        mutableBarsVisible.value = visible
    }

    /**
     * Points out [ayah] on [page], or the ayahs from it to [last], which the reader is jumping to from a search result
     * or a link. The bars hide, so that they cover no line of the page: a tap to hide them would clear the highlight.
     */
    fun showFoundAyah(
        page: Int,
        ayah: AyahKey,
        last: Int = ayah.ayah,
    ) {
        if (!Mushaf.isValidPage(page)) return
        autoHide?.cancel()
        mutableBarsVisible.value = false
        mutableFoundAyah.value = PageSelection(page, PageHit.Ayah(ayah, last))
    }

    /**
     * Opens the study of a word or the actions of an ayah. [fromPage] when the reader did it on the mushaf page
     * itself, with a long press or a tap on a number: they know the gestures now, and the tip that teaches them goes
     * for good. The tafsir list's long press is not one of them.
     */
    fun select(
        selection: PageSelection,
        fromPage: Boolean = false,
    ) {
        mutableFoundAyah.value = null
        mutableSelection.value = selection
        if (fromPage) studyTip.close()
    }

    fun clearSelection() {
        mutableSelection.value = null
    }

    /**
     * The page the reader opened by itself, the last one or the first in a new install, is not a new place: saved with
     * the time of now, it would outdo the place read since on another device of the account.
     */
    @OptIn(FlowPreview::class)
    private suspend fun recordPages() {
        var here: Int? = null
        settledPage
            .filterNotNull()
            .debounce(LAST_PAGE_SAVE_DELAY)
            .distinctUntilChanged()
            .collect { page ->
                val opened = here == null && page == startPage.value
                here = page
                if (!opened) logger.attempt("save the last page") { settings.setLastPage(page) }
                logger.attempt("record page $page in the reading history") { sessions.onPage(page) }
            }
    }

    companion object {
        /** The bars hide this long after the first page appears, unless the reader toggled them first. */
        val BARS_AUTO_HIDE_DELAY = 1000.milliseconds

        /** How long the pager must rest on a page before it is stored as the last read page and in the history. */
        val LAST_PAGE_SAVE_DELAY = 500.milliseconds
    }
}

/** Clears the page for something that moves or reads it. Its own controls stay. */
internal fun ReaderViewModel.hideBars() = setBarsVisible(false)
