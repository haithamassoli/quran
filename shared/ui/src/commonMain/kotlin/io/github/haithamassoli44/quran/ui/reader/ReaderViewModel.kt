package io.github.haithamassoli44.quran.ui.reader

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.Mushaf
import io.github.haithamassoli44.quran.core.mushaf.MushafPage
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkRepository
import io.github.haithamassoli44.quran.data.history.ReadingHistoryRepository
import io.github.haithamassoli44.quran.data.mushaf.MushafRepository
import io.github.haithamassoli44.quran.data.settings.SettingsRepository
import io.github.haithamassoli44.quran.ui.bookmarks.colorByAyah
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

/** A page ready to draw: the page data and its header text, which needs the surah names. */
@Immutable
internal data class ReaderPage(
    val page: MushafPage,
    /** The surah names of the header, joined with spaces, e.g. «الإخلاص الفلق الناس». */
    val surahNames: String,
)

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
 * @param initialPage the page the reader was opened on; `null` or an invalid page opens the last read page.
 */
internal class ReaderViewModel(
    private val initialPage: Int?,
    private val mushaf: MushafRepository,
    bookmarks: BookmarkRepository,
    private val settings: SettingsRepository,
    history: ReadingHistoryRepository,
    private val logger: Logger,
    clock: Clock = Clock.System,
) : ViewModel() {
    private val sessions = ReadingSessionTracker(history, clock)
    private val mutableStartPage = MutableStateFlow<Int?>(null)

    /** The page to open the pager on; `null` until the last read page has been read from storage. */
    val startPage: StateFlow<Int?> = mutableStartPage.asStateFlow()

    /** The bookmarked ayahs and their colours: the page highlights them and badges their markers. */
    val bookmarkColors: StateFlow<Map<AyahKey, BookmarkColor>> =
        bookmarks.bookmarks
            .map { list -> list.colorByAyah() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = emptyMap())

    /** Shade alternating topic sections. */
    val topicSections: StateFlow<Boolean> =
        settings.topicSections.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = true)

    private val mutableBarsVisible = MutableStateFlow(true)

    /** Whether the top and bottom bars (and the system bars) are shown. */
    val barsVisible: StateFlow<Boolean> = mutableBarsVisible.asStateFlow()

    private val mutableSelection = MutableStateFlow<PageSelection?>(null)
    val selection: StateFlow<PageSelection?> = mutableSelection.asStateFlow()

    private val mutablePageGuide = MutableStateFlow<PageGuide?>(null)

    /** The surahs and juz of every page, for the page slider's preview; `null` until the indexes are read. */
    val pageGuide: StateFlow<PageGuide?> = mutablePageGuide.asStateFlow()

    private val settledPage = MutableStateFlow<Int?>(null)
    private var autoHide: Job? = null

    init {
        viewModelScope.launch { mutableStartPage.value = resolveStartPage() }
        viewModelScope.launch { mutablePageGuide.value = loadPageGuide() }
        viewModelScope.launch { recordPages() }
        // Like Ayah: the bars greet the reader when the first page appears, then get out of the way of the page.
        autoHide =
            viewModelScope.launch {
                startPage.filterNotNull().first()
                delay(BARS_AUTO_HIDE_DELAY)
                mutableBarsVisible.value = false
            }
    }

    /** The pager came to rest on [page]. */
    fun onPageSettled(page: Int) {
        if (Mushaf.isValidPage(page)) settledPage.value = page
    }

    /**
     * The reader is about to jump to [page] from the index, a bookmark or the page slider, rather than turn
     * to it: the reading history starts a new session there.
     */
    fun onJump(page: Int) {
        if (Mushaf.isValidPage(page)) sessions.onJump(page)
    }

    fun toggleBars() {
        autoHide?.cancel()
        mutableBarsVisible.value = !mutableBarsVisible.value
    }

    fun select(selection: PageSelection) {
        mutableSelection.value = selection
    }

    fun clearSelection() {
        mutableSelection.value = null
    }

    /** Loads page [number] with its header text; `null` when it cannot be read (the error is logged). */
    suspend fun loadPage(number: Int): ReaderPage? =
        try {
            val page = mushaf.page(number)
            val names = mushaf.surahs().associate { it.number to it.nameArabic }
            ReaderPage(page, page.headerSurahs.mapNotNull(names::get).joinToString(" "))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.e(e) { "Could not load page $number" }
            null
        }

    /**
     * The guide built from the surah and juz indexes; `null` when they cannot be read (the error is logged), in
     * which case the slider names pages only.
     */
    private suspend fun loadPageGuide(): PageGuide? =
        try {
            PageGuide(mushaf.surahs(), mushaf.juzs())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.w(e) { "Could not read the indexes for the page slider" }
            null
        }

    private suspend fun resolveStartPage(): Int {
        initialPage?.takeIf(Mushaf::isValidPage)?.let { return it }
        return settings.lastPage.first()?.takeIf(Mushaf::isValidPage) ?: 1
    }

    @OptIn(FlowPreview::class)
    private suspend fun recordPages() {
        settledPage
            .filterNotNull()
            .debounce(LAST_PAGE_SAVE_DELAY)
            .distinctUntilChanged()
            .collect { page ->
                attempt("save the last page") { settings.setLastPage(page) }
                attempt("record page $page in the reading history") { sessions.onPage(page) }
            }
    }

    /** Runs [block], logging a failure: a page that cannot be recorded must not stop the next ones. */
    private suspend fun attempt(
        what: String,
        block: suspend () -> Unit,
    ) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.w(e) { "Could not $what" }
        }
    }

    companion object {
        /** The bars hide this long after the first page appears, unless the reader toggled them first. */
        val BARS_AUTO_HIDE_DELAY = 1000.milliseconds

        /** How long the pager must rest on a page before it is stored as the last read page and in the history. */
        val LAST_PAGE_SAVE_DELAY = 500.milliseconds
    }
}
