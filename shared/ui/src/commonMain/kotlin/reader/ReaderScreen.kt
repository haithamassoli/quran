package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.index.IndexDrawerContent
import com.haithamassoli.aywabayan.ui.pack.MemoryPressure
import com.haithamassoli.aywabayan.ui.pack.packModule
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGuide
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import com.haithamassoli.aywabayan.ui.search.ReaderSearch
import com.haithamassoli.aywabayan.ui.search.SearchHit
import com.haithamassoli.aywabayan.ui.search.SearchUiState
import com.haithamassoli.aywabayan.ui.search.SearchViewModel
import com.haithamassoli.aywabayan.ui.search.coversPage
import com.haithamassoli.aywabayan.ui.study.AyahActionsSheet
import com.haithamassoli.aywabayan.ui.study.StudyPanelSheet
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module

/**
 * The mushaf reader: 604 pages in a right-to-left pager or continuous vertical list drawn the way the Ayah app draws them, with
 * the top/bottom bars toggled by a tap, the index drawer ([com.haithamassoli.aywabayan.ui.index.IndexDrawerContent])
 * opening from the right edge, the search ([ReaderSearch]) opening over the page from the top bar, and the study
 * sheets ([com.haithamassoli.aywabayan.ui.study.AyahActionsSheet],
 * [com.haithamassoli.aywabayan.ui.study.StudyPanelSheet]) opening on long-press.
 *
 * @param initialPage page to open; `null` opens the last read page (or page 1).
 */
@Composable
fun ReaderScreen(
    initialPage: Int?,
    onOpenSettings: () -> Unit,
    onOpenTafsir: (AyahKey) -> Unit,
    onOpenTafsirPicker: () -> Unit,
    onOpenListening: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = koinViewModel<ReaderViewModel> { parametersOf(initialPage) }
    val startPage by viewModel.startPage.collectAsStateWithLifecycle()

    // The app shows the reader only once the data pack is ready; until the last read page has been read, which
    // takes a moment, the empty page background stands in.
    Box(modifier.fillMaxSize().background(AyWaBayanThemeTokens.colors.quranBackground)) {
        startPage?.let { Reader(viewModel, it, onOpenSettings, onOpenTafsir, onOpenTafsirPicker, onOpenListening) }
    }
}

@Composable
private fun Reader(
    viewModel: ReaderViewModel,
    startPage: Int,
    onOpenSettings: () -> Unit,
    onOpenTafsir: (AyahKey) -> Unit,
    onOpenTafsirPicker: () -> Unit,
    onOpenListening: () -> Unit,
) {
    val panels = rememberReaderPanels()
    val pageMode by viewModel.pageMode.collectAsStateWithLifecycle()
    // The tafsir mode keeps the bars: its pages scroll, and a tap on them does not hide the bars.
    val practicing = panels.practicing
    val mode = ReaderMode.current(pageMode, practicing)
    val tafsirMode = mode == ReaderMode.TAFSIR
    val barsVisible = viewModel.barsVisible.collectAsStateWithLifecycle().value || tafsirMode
    ReaderAwake(viewModel.keepAwake)
    val longPressed by viewModel.selection.collectAsStateWithLifecycle()
    val pageGuide by viewModel.pageGuide.collectAsStateWithLifecycle()
    val vertical by viewModel.verticalScroll.collectAsStateWithLifecycle()
    val scroll = panels.scroll
    val position =
        rememberReaderPosition(startPage, vertical || scroll.active, tafsirMode, practicing, viewModel::onPageSettled)
    scroll.StartEffect(position.autoScroll)
    val listening = rememberReaderListening(position, viewModel.pages, follow = !tafsirMode, viewModel::onJump)
    val sessions = remember(scroll, listening) { ReaderSessions(scroll, listening) }
    val listenFromPage = rememberListenFromPage(position, viewModel.pages, sessions::listen)
    val practice = if (practicing) rememberPractice(viewModel, position) else null
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val search = openSearch(panels.searching)
    val overlays = ReaderOverlays(panels.searching, drawerState.isOpen, longPressed, panels.display)
    // Remembered: a new lambda on each recomposition of the reader would make a new draw modifier, and that redraws
    // the whole page under it.
    val pageUnderSearch = remember(search) { Modifier.fillMaxSize().hiddenUnder(search) }
    val behindSearch = remember(search) { Modifier.fillMaxSize().silentUnder(search) }

    // The search shows the status bar even when the bars had hidden themselves just before it opened.
    // Memorization is full screen: only its own rows stay, the top bar and the system bars give the page room.
    SystemBarsVisibilityEffect(visible = (barsVisible && !practicing) || panels.searching)

    // Every caller jumps (the index, a bookmark, the page slider); turning pages goes through the pager alone.
    val navigateToPage: (Int) -> Unit = { page ->
        viewModel.onJump(page)
        scope.launch { position.jump(page - 1) }
    }

    val openSearchHit: (SearchHit) -> Unit = { hit ->
        panels.searching = false
        if (hit is SearchHit.Ayah) viewModel.showFoundAyah(hit.page, hit.ayah.key)
        navigateToPage(hit.page)
    }
    ReaderBack(panels.back)

    IndexDrawerHost(
        drawerState = drawerState,
        gesturesEnabled = overlays.drawerGestures(barsVisible, practicing),
        drawerContent = {
            IndexDrawerContent(
                // The settled page, not the current one: that flips halfway through a swipe, and the hidden drawer
                // would update its lists in the middle of the page animation.
                currentPage = { position.settledPage + 1 },
                onNavigateToPage = { page ->
                    navigateToPage(page)
                    scope.launch { drawerState.close() }
                },
            )
        },
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(behindSearch) {
                // Controls that stay on screen must not cover the first or last line of the page.
                val docked = practicing || sessions.docked
                val page =
                    if (docked) pageUnderSearch.padding(dockedBarPadding(practice, tafsirMode)) else pageUnderSearch
                Box(page.fadesInOn(tafsirMode)) {
                    PagesInMode(position, mode, practice, longPressed, listening.selection, onOpenTafsirPicker)
                }
                ReaderControls(
                    barsVisible,
                    mode,
                    practice,
                    position,
                    pageGuide,
                    volumeButtons =
                        viewModel.volumeButtons.collectAsStateWithLifecycle().value && !listening.playing,
                    obscured = overlays.obscured,
                    session = sessions.controls(position.autoScroll, navigateToPage, onOpenListening),
                    actions =
                        ReaderActions(
                            index = { scope.launch { drawerState.open() } },
                            listen = listenFromPage,
                            scroll =
                                {
                                    viewModel.hideBars()
                                    sessions.beginScroll()
                                }.takeUnless { tafsirMode },
                            display = { panels.display = true },
                        ),
                    openSearch = { panels.searching = true },
                    onOpenSettings,
                    onOpenTafsirPicker,
                    selectMode = { choice ->
                        when (choice) {
                            ReaderMode.PRACTICE -> {
                                sessions.endAll()
                                panels.practicing = true
                            }

                            ReaderMode.LISTENING -> {
                                sessions.openListeningMode(onOpenListening)
                            }

                            else -> {
                                scroll.end()
                                choice.saved?.let(viewModel::setPageMode)
                            }
                        }
                    },
                    endPractice = { panels.practicing = false },
                    navigateToPage,
                )
            }
            SearchOverPage(search, close = { panels.searching = false }, openSearchHit)
        }
    }

    if (panels.display) {
        DisplaySheet(scroll.active, tafsirMode, scroll::end, onDismiss = { panels.display = false })
    }
    SelectionSheet(longPressed, viewModel::clearSelection, onOpenTafsir, sessions::listen.takeUnless { practicing })
}

@Composable
private fun SearchOverPage(
    search: OpenSearch?,
    close: () -> Unit,
    onOpen: (SearchHit) -> Unit,
) {
    if (search == null) return
    ReaderSearch(
        viewModel = search.viewModel,
        state = { search.state.value },
        onClose = close,
        onOpen = onOpen,
        modifier = Modifier.fadesIn(),
    )
}

/** What a long press opened: the study of a word, or the actions on an ayah. */
@Composable
private fun SelectionSheet(
    selection: PageSelection?,
    dismiss: () -> Unit,
    onOpenTafsir: (AyahKey) -> Unit,
    onListen: ((AyahKey) -> Unit)?,
) {
    when (val hit = selection?.hit) {
        null -> {}

        is PageHit.Word -> {
            StudyPanelSheet(word = hit.word, page = selection.page, onDismiss = dismiss)
        }

        is PageHit.Ayah -> {
            AyahActionsSheet(
                hit.ayah,
                onDismiss = dismiss,
                onOpenTafsir = { key ->
                    dismiss()
                    onOpenTafsir(key)
                },
                onListen = onListen,
            )
        }
    }
}

/** The search's view model and the state it shows, while the search is open. */
private class OpenSearch(
    val viewModel: SearchViewModel,
    val state: State<SearchUiState>,
)

/**
 * The search while it is [open], null while it is closed. The reader collects its state itself, for
 * [hiddenUnder], and hands the same [State] to the search, so both see a new state in the same frame.
 */
@Composable
private fun openSearch(open: Boolean): OpenSearch? {
    if (!open) return null
    val viewModel = koinViewModel<SearchViewModel>()
    val state = viewModel.state.collectAsStateWithLifecycle()
    return remember(viewModel, state) { OpenSearch(viewModel, state) }
}

/**
 * Skips drawing the page while [search] covers it: results, a message or the progress fill the screen with opaque
 * backgrounds ([coversPage]). Under a scrolling result list the page was otherwise drawn again on every frame, and
 * its texts held places in the GPU's glyph cache that the Quran text of the results needed. The state is read while
 * drawing, so the page shows again in the very frame the search shows its scrim or closes.
 */
private fun Modifier.hiddenUnder(search: OpenSearch?): Modifier =
    drawWithContent { if (search?.state?.value?.coversPage != true) drawContent() }

/**
 * Takes the page and the bars out of the accessibility tree while [search] is open, so TalkBack and VoiceOver
 * cannot move to them. The search is drawn over them in the same window, not in a dialog, so nothing else stops
 * a screen reader there, and the search takes their touches ([ReaderSearch]) whether its scrim or its results show.
 */
private fun Modifier.silentUnder(search: OpenSearch?): Modifier = if (search == null) this else clearAndSetSemantics {}

/**
 * Room around the page for a bar that never hides: the controls of a running session below it, and the status bar
 * above it. The page is centred in the height it gets, so once the bar takes the bottom its top would climb to the
 * edge of the screen, under the notch or the Dynamic Island and the rounded corners. The tafsir list keeps its own
 * room under the top bar ([readerContentPadding]). The memorization has rows above and below the page
 * ([practicePadding]).
 */
@Composable
private fun dockedBarPadding(
    practice: Memorization?,
    tafsir: Boolean,
): PaddingValues {
    if (practice != null) return practicePadding(practice)
    val density = LocalDensity.current
    val top = if (tafsir) 0.dp else with(density) { WindowInsets.stableStatusBars.getTop(this).toDp() }
    val bottom = with(density) { WindowInsets.stableNavigationBars.getBottom(this).toDp() }
    return PaddingValues(top = top, bottom = bottom + sessionBarHeight() + FloatingBarMargin)
}

/** Koin bindings of the reader feature. */
val readerModule: Module =
    module {
        includes(packModule)
        // Observed once, with the pages' creation, as PackImageCache is.
        single { TajweedPages(get()).also { pages -> get<MemoryPressure>().observe { pages.trim() } } }
        viewModel { params ->
            ReaderViewModel(
                initialPage = params.getOrNull<Int>(),
                mushaf = get(),
                bookmarks = get(),
                saved = get(),
                settings = get(),
                history = get(),
                logger = get(),
            )
        }
    }

@Composable
private fun BoxScope.ReaderControls(
    barsVisible: Boolean,
    mode: ReaderMode,
    practice: Memorization?,
    position: ReaderPosition,
    pageGuide: PageGuide?,
    volumeButtons: Boolean,
    obscured: Boolean,
    session: (@Composable () -> Unit)?,
    actions: ReaderActions,
    openSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTafsirPicker: () -> Unit,
    selectMode: (ReaderMode) -> Unit,
    endPractice: () -> Unit,
    navigateToPage: (Int) -> Unit,
) {
    ReaderTopBar(
        visible = barsVisible && practice == null,
        onOpenIndex = actions.index,
        onOpenSearch = openSearch,
        onOpenSettings = onOpenSettings,
        modifier = Modifier.align(Alignment.TopCenter),
        title = { vertical ->
            ModeTitle(mode, onOpenTafsirPicker, selectMode, vertical) { position.autoScroll?.stop() }
        },
    )
    // Entering and leaving the memorization swaps one bar for another; whichever comes slides up into place.
    val swapped = rememberSwapped(practice != null)
    if (practice != null) {
        val exits = PracticeExits(actions.index, onOpenSettings, exit = endPractice)
        PracticeTopRow(
            practice,
            exits,
            Modifier.align(Alignment.TopCenter).then(if (swapped) Modifier.fadesIn() else Modifier),
        )
        PracticeBar(
            practice,
            paused = obscured || position.moving,
            volumeButtons = volumeButtons,
            navigateToPage,
            exits,
            Modifier.align(Alignment.BottomCenter).then(if (swapped) Modifier.fadesIn(BarHeight / 2) else Modifier),
        )
    } else {
        position.autoScroll?.let { AutoScrollEffect(it, obscured) }
        if (volumeButtons && !obscured) {
            val scope = rememberCoroutineScope()
            VolumeButtonEffect { forward -> scope.launch { position.turn(forward) } }
        }
        ReaderBottomBar(
            visible = barsVisible,
            currentPage = { position.currentPage + 1 },
            guide = pageGuide,
            actions = actions,
            onNavigateToPage = navigateToPage,
            modifier =
                Modifier.align(Alignment.BottomCenter).then(if (swapped) Modifier.fadesIn(BarHeight / 2) else Modifier),
            session = session,
        )
    }
}

/** Whether [practicing] has changed since the reader opened. The bar it opens with is simply there. */
@Composable
private fun rememberSwapped(practicing: Boolean): Boolean {
    val first = remember { practicing }
    var swapped by remember { mutableStateOf(false) }
    if (practicing != first) swapped = true
    return swapped
}

/** Back leaves what is open over the page first; with nothing open it is the system's. */
@Composable
private fun ReaderBack(close: (() -> Unit)?) {
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = close != null,
        onBackCompleted = { close?.invoke() },
    )
}

/** Drawer gestures can start only on an unobstructed reader. A visible overlay pauses timed practice. */
private class ReaderOverlays(
    private val searching: Boolean,
    private val drawerOpen: Boolean,
    selection: PageSelection?,
    display: Boolean,
) {
    val obscured = searching || drawerOpen || selection != null || display

    fun drawerGestures(
        bars: Boolean,
        practicing: Boolean,
    ) = drawerOpen || (bars && !searching && !practicing)
}
