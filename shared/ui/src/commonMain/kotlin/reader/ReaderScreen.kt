package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.links.LinkMode
import com.haithamassoli.aywabayan.core.settings.SettingsSection
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.SystemBack
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetPlace
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.downloads.IndexedTajweedFiles
import com.haithamassoli.aywabayan.ui.downloads.TajweedDownload
import com.haithamassoli.aywabayan.ui.index.IndexDrawerContent
import com.haithamassoli.aywabayan.ui.pack.MemoryPressure
import com.haithamassoli.aywabayan.ui.pack.packModule
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import com.haithamassoli.aywabayan.ui.search.ReaderSearch
import com.haithamassoli.aywabayan.ui.search.SearchHit
import com.haithamassoli.aywabayan.ui.search.SearchUiState
import com.haithamassoli.aywabayan.ui.search.SearchViewModel
import com.haithamassoli.aywabayan.ui.search.TafsirSearchDestinations
import com.haithamassoli.aywabayan.ui.search.coversPage
import com.haithamassoli.aywabayan.ui.settings.ReviewPromptEffect
import com.haithamassoli.aywabayan.ui.study.AyahActionsSheet
import com.haithamassoli.aywabayan.ui.study.StudyPanelSheet
import com.haithamassoli.aywabayan.ui.wird.countsTouches
import com.haithamassoli.aywabayan.ui.wird.rememberWirdDoor
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/**
 * The mushaf reader: 604 pages in a right-to-left pager or continuous vertical list drawn the way the Ayah app draws them, with
 * the top/bottom bars toggled by a tap, the index drawer ([com.haithamassoli.aywabayan.ui.index.IndexDrawerContent])
 * opening from the right edge, the search ([ReaderSearch]) opening over the page from the top bar, and the study
 * sheets ([com.haithamassoli.aywabayan.ui.study.AyahActionsSheet],
 * [com.haithamassoli.aywabayan.ui.study.StudyPanelSheet]) opening on long-press, the ayah actions also on a tap on
 * an ayah number. A tip teaches both gestures once ([StudyTip]).
 *
 * @param onOpenTafsir opens the tafsir screen of an ayah, on the tafsir a saved mark names (a source id) or `null`,
 *   and on the reader's annotation there that the collection opened, if any.
 * @param tafsirSearch where the search in the tafsirs leads.
 */
@Composable
fun ReaderScreen(
    onOpenSettings: (SettingsSection?) -> Unit,
    onOpenTafsir: (AyahKey, String?, String?) -> Unit,
    tafsirSearch: TafsirSearchDestinations,
    onOpenTafsirPicker: () -> Unit,
    onOpenListening: () -> Unit,
    onOpenHifz: (tests: Boolean) -> Unit,
    onOpenWird: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = koinViewModel<ReaderViewModel>()
    val startPage by viewModel.startPage.collectAsStateWithLifecycle()

    // The app shows the reader only once the data pack is ready; until the last read page has been read, which
    // takes a moment, the empty page background stands in.
    Box(modifier.fillMaxSize().background(AyWaBayanThemeTokens.colors.quranBackground)) {
        startPage?.let {
            Reader(
                viewModel,
                it,
                onOpenSettings,
                onOpenTafsir,
                tafsirSearch,
                onOpenTafsirPicker,
                onOpenListening,
                onOpenHifz,
                onOpenWird,
            )
        }
    }
}

@Composable
private fun Reader(
    viewModel: ReaderViewModel,
    startPage: Int,
    onOpenSettings: (SettingsSection?) -> Unit,
    onOpenTafsir: (AyahKey, String?, String?) -> Unit,
    tafsirSearch: TafsirSearchDestinations,
    onOpenTafsirPicker: () -> Unit,
    onOpenListening: () -> Unit,
    onOpenHifz: (tests: Boolean) -> Unit,
    onOpenWird: () -> Unit,
) {
    val panels = rememberReaderPanels(practicing = viewModel.openPractice.reopen)
    // Every way in and out of memorization (the mode menu, «إنهاء», Back) goes through this one state.
    LaunchedEffect(panels) {
        snapshotFlow { panels.practicing }.collect { open ->
            viewModel.openPractice.session.onChange(open)
            // Its controls greet the reader and stay until they go on recalling, whatever the bars did before.
            if (open) viewModel.setBarsVisible(true) else viewModel.practiceSessions.listen.leave()
        }
    }
    val pageMode by viewModel.pageMode.collectAsStateWithLifecycle()
    val practicing = panels.practicing
    val mode = ReaderMode.current(pageMode, practicing)
    val textPages = mode.textPages
    val barsShown = barsShown(viewModel, mode)
    val barsVisible = barsShown()
    ReaderAwake(viewModel.keepAwake)
    ReaderDoNotDisturb(viewModel.doNotDisturb)
    val longPressed by viewModel.selection.collectAsStateWithLifecycle()
    val pageGuide by viewModel.pageGuide.collectAsStateWithLifecycle()
    val vertical by viewModel.verticalScroll.collectAsStateWithLifecycle()
    val compactSpread by viewModel.compactSpread.collectAsStateWithLifecycle()
    val scroll = panels.scroll
    val position =
        rememberReaderPosition(
            startPage,
            verticalScroll = vertical,
            scrolling = scroll.active,
            compactSpread,
            mode,
            viewModel::onPageSettled,
        )
    scroll.StartEffect(position)
    val voice = rememberVoiceFollow(viewModel, mode, position)
    val aside = { isPageTaken(scroll, voice) }
    val listening =
        rememberReaderListening(position, viewModel.pages, mode.followsRecitation, aside, viewModel::onJump)
    val sessions = rememberReaderSessions(scroll, listening, voice)
    val listenFromPage = rememberListenFromPage(position, viewModel.pages, sessions::listen)
    val practice = if (practicing) rememberPractice(viewModel, position) else null
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val search = openSearch(panels.searching)
    val overlays = ReaderOverlays(panels.searching, drawerState.isOpen, longPressed, panels.sheet)
    val popups = remember { ReaderPopups() }
    // Plain reading, for the store's review prompt: not memorization, reading aloud, listening, the automatic scroll,
    // the search, the drawer, a sheet or a popup.
    ReviewPromptEffect(calm = overlays.plainReading(practicing, sessions.busy, popups))
    // Remembered: a new lambda on each recomposition of the reader would make a new draw modifier, and that redraws
    // the whole page under it.
    val windowShape = LocalWindowShape.current
    val pageUnderSearch = remember(search, windowShape) { Modifier.fillMaxSize().hiddenUnder(search, windowShape) }
    val behindSearch = remember(search) { Modifier.fillMaxSize().silentUnder(search) }

    ReaderWirdEffect(mode, position, voice, covered = overlays.obscured, reciting = listening.playing)

    // The drawer's target, so the bars come with it as it slides in and leave as it closes.
    val indexOpen = drawerState.targetValue == DrawerValue.Open
    SystemBarsVisibilityEffect(systemBarsShown(barsVisible, practicing, panels.searching, indexOpen, windowShape))

    // Every caller jumps (the index, a bookmark, the page slider); turning pages goes through the pager alone.
    val navigateTo: (Int, AyahKey?) -> Job = { page, ayah ->
        viewModel.onJump(page)
        position.aim(page - 1, ayah)
        scope.launch { position.jump(page - 1, ayah) }
    }
    val opened = openPages(position, mode) { ReaderMode.current(viewModel.pageMode.value, panels.practicing) }
    val navigateToPage: (Int) -> Unit = { page ->
        // A search result is pointed out before the jump to its page.
        val found = viewModel.foundAyah.value?.takeIf { it.page == page }
        val departure = listening.leave()
        val jump = navigateTo(page, found?.hit?.ayah)
        scope.launch { listening.arrive(departure, jump, position, opened) }
    }

    // From the mode menu, in the top bar and in the side rails.
    val selectMode: (ReaderMode) -> Unit = { choice ->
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
    }

    val openSearchHit: (SearchHit) -> Unit = { hit ->
        panels.searching = false
        if (hit is SearchHit.Ayah) viewModel.showFoundAyah(hit.page, hit.ayah.key)
        navigateToPage(hit.page)
    }
    // The portion was begun on the hub, so leaving it leads back there.
    val leaveHifz = {
        panels.practicing = panels.hifz.end()
        onOpenHifz(false)
    }
    val portion = rememberPortion(panels, practice, navigateToPage, leaveHifz)
    ReaderRestEffect(portion, drawerState, sessions)
    SystemBack(panels.backFrom(leaveHifz) ?: voice::end.takeIf { voice.running })
    ReaderShortcutEffect { chosen, target ->
        viewModel.clearSelection()
        ReaderShortcutTarget(panels, drawerState, sessions, navigateToPage, onOpenTafsir)
            .open(chosen, target, viewModel)
    }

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
                // The page turns to the ayah too, so that back from the tafsir finds the reader there. The drawer
                // snaps shut before the tafsir opens: an animated close would be cancelled as the reader leaves the
                // screen, and back would find the drawer still open.
                onOpenTafsir = { page, key, source, annotation ->
                    navigateToPage(page)
                    scope.launch {
                        drawerState.snapTo(DrawerValue.Closed)
                        onOpenTafsir(key, source, annotation)
                    }
                },
                // Over the index, which stays where it is: a reader may look at one surah after another.
                onOpenSurahInfo = { panels.surah = SurahRequest(it) },
            )
        },
    ) {
        Box(Modifier.fillMaxSize().countsTouches()) {
            Box(behindSearch) {
                // Controls that stay on screen must not cover the first or last line of the page.
                val room = pagePadding(practice, textPages, docked = practicing || sessions.docked, portion)
                val onTap = pageTap(viewModel, mode, practice)
                val page = pageUnderSearch.inRoom(room, onTap.takeIf { practicing })
                // A fade between the mushaf and the text pages, and between the two kinds of text pages; none between the
                // mushaf's own views, which draw the same page.
                val keys = !practicing && !overlays.obscured
                Box(
                    page
                        .slidesUnder(practice)
                        .fadesInOn(mode.takeIf { textPages })
                        .turnedByKeys(position, mode, barsShown, keys),
                ) {
                    PagesInMode(
                        position,
                        mode,
                        practice,
                        longPressed,
                        recited = { sessions.recited },
                        repeated = { sessions.repeated },
                        followed = voice.following,
                        moving = sessions.moving,
                        barsVisible = barsShown,
                        onTap = onTap,
                        onOpenTafsirPicker = onOpenTafsirPicker,
                        onOpenSimilar = panels.similarOpener(reciting = voice.running),
                        onOpenSurah = panels::openSurah,
                    )
                }
                ReaderControls(
                    barsVisible,
                    viewModel::toggleBars,
                    viewModel::hideBars,
                    mode,
                    practice,
                    position,
                    pageGuide,
                    volumeButtons =
                        viewModel.volumeButtons.collectAsStateWithLifecycle().value && !listening.playing,
                    obscured = overlays.obscured,
                    popups = popups,
                    session =
                        sessions.controls(
                            position.autoScroll,
                            { page, ayah -> navigateTo(page, ayah) },
                            onOpenListening,
                        ),
                    actions =
                        ReaderActions(
                            index = { scope.launch { drawerState.open() } },
                            listen = listenFromPage,
                            scroll =
                                {
                                    viewModel.hideBars()
                                    sessions.beginScroll()
                                }.takeUnless { mode == ReaderMode.TAFSIR },
                            display = { panels.display = true },
                            tajweedKey = {
                                position.autoScroll?.stop()
                                panels.tajweedKey = true
                            },
                            follow = { sessions.follow(viewModel::hideBars) }.takeIf { mode.followsVoice },
                            hifz = onOpenHifz,
                            wird = rememberWirdDoor(onOpenWird),
                        ),
                    openSearch = { panels.searching = true },
                    onOpenSettings,
                    onOpenTafsirPicker,
                    selectMode = selectMode,
                    endPractice = { panels.practicing = false },
                    navigateToPage,
                    sheetRequest = panels.sheetRequest,
                    sheetRequestDone = { panels.sheetRequest = null },
                    portion = portion,
                )
                val studyTip by viewModel.studyTip.pending.collectAsStateWithLifecycle()
                val found by viewModel.foundAyah.collectAsStateWithLifecycle()
                StudyTip(
                    visible =
                        studyTipShown(
                            studyTip,
                            mode,
                            overlays.obscured || popups.any || pinchTipPending(mode),
                            scrolling = sessions.moving,
                            pointing = found != null,
                        ),
                    barsVisible = barsVisible,
                    onClose = viewModel.studyTip::close,
                )
            }
            SearchOverPage(search, close = { panels.searching = false }, openSearchHit, tafsirSearch)
        }
    }

    TajweedKeyPanel(panels, position)
    if (panels.display) {
        DisplaySheet(
            scroll.active,
            mode.takeIf { textPages },
            scroll::end,
            onDismiss = { panels.display = false },
            place = readerSheetPlace(position, practicing, sizesText = textPages),
        )
    }
    SelectionSheet(
        longPressed,
        viewModel::clearSelection,
        { key -> onOpenTafsir(key, null, null) },
        sessions::listen.takeUnless { practicing },
        onSimilar = panels.similarOpener(),
        mode = mode.linkMode,
        place = readerSheetPlace(position, practicing, longPressed?.page),
    )
    // What the card leads to would be under the index it was opened from.
    SurahSheets(
        panels,
        onOpenTafsir = { ayah ->
            // Shut before the tafsir opens, as from the index itself.
            scope.launch {
                drawerState.snapTo(DrawerValue.Closed)
                onOpenTafsir(ayah, null, null)
            }
        },
        onListen =
            { ayah: AyahKey ->
                scope.launch { drawerState.close() }
                sessions.listen(ayah)
            }.takeUnless { practicing },
        mode = mode.linkMode,
        place = readerSheetPlace(position, practicing, panels.surah?.page),
    )
    ReadingSimilarSheet(panels, readerSheetPlace(position, practicing, panels.similar?.page))
}

/**
 * Whether the top and the bottom bar are shown. Asked rather than told, so that the pages, which hardly look at it, are
 * not composed again each time the bars show or hide ([PagesInMode]).
 */
@Composable
private fun barsShown(
    viewModel: ReaderViewModel,
    mode: ReaderMode,
): () -> Boolean {
    val shown by viewModel.barsVisible.collectAsStateWithLifecycle()
    return { shown || mode.keepsBars }
}

/**
 * What a tap on the page that is not for a word or a number does. The tafsir mode keeps its bars: it has nothing to show
 * or hide. Nor has it in the memorization where the controls stand beside the page, or while a
 * take listens ([hidesControls]).
 */
@Composable
private fun pageTap(
    viewModel: ReaderViewModel,
    mode: ReaderMode,
    practice: Memorization?,
): () -> Unit {
    val toggles = !mode.keepsBars && practice?.hidesControls(LocalWindowShape.current) != false
    return { if (toggles) viewModel.toggleBars() }
}

/**
 * Lays the page out inside [room]. With [onTapAround] a tap in the room does the same as one on the page: over a
 * memorization page, beside a notch, it is out of the page's own reach. The page takes the taps inside it first.
 */
@Composable
private fun Modifier.inRoom(
    room: PaddingValues?,
    onTapAround: (() -> Unit)?,
): Modifier {
    val current by rememberUpdatedState(onTapAround)
    val taps =
        if (onTapAround == null) this else pointerInput(Unit) { detectTapGestures { current?.invoke() } }
    return if (room == null) taps else taps.padding(room)
}

@Composable
private fun SearchOverPage(
    search: OpenSearch?,
    close: () -> Unit,
    onOpen: (SearchHit) -> Unit,
    destinations: TafsirSearchDestinations,
) {
    if (search == null) return
    ReaderSearch(
        viewModel = search.viewModel,
        state = { search.state.value },
        onClose = close,
        onOpen = onOpen,
        destinations = destinations,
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
    onSimilar: ((ComparisonRequest) -> Unit)?,
    mode: LinkMode,
    place: SheetPlace,
) {
    val page = selection?.page ?: return
    val openSimilar =
        onSimilar?.let { open ->
            { ayah: AyahKey ->
                dismiss()
                open(ComparisonRequest(page, ayah))
            }
        }
    val openTafsir = { ayah: AyahKey ->
        dismiss()
        onOpenTafsir(ayah)
    }
    when (val hit = selection.hit) {
        is PageHit.Word -> {
            StudyPanelSheet(
                word = hit.word,
                page = selection.page,
                onDismiss = dismiss,
                onOpenTafsir = openTafsir,
                onListen = onListen,
                onSimilar = openSimilar,
                mode = mode,
                place = place,
            )
        }

        is PageHit.Ayah -> {
            AyahActionsSheet(
                hit.ayah,
                onDismiss = dismiss,
                onOpenTafsir = openTafsir,
                onListen = onListen,
                onSimilar = openSimilar,
                mode = mode,
                place = place,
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
    // Every time: the last one may have come before the data pack.
    LaunchedEffect(viewModel) { viewModel.tafsirs.prepare() }
    return remember(viewModel, state) { OpenSearch(viewModel, state) }
}

/**
 * Whether the status and navigation bars show. The search shows them even when the bars had hidden themselves just
 * before it opened, and so does the index, over memorization too: it keeps the room of the status bar at its top.
 * Memorization is full screen: only its own rows stay, the top bar and the system bars give the page room. The rails
 * of a cover screen take its whole right edge, where the iPhone Duo's cover puts its status bar
 * ([statusBarOverCoverRails]): there it stays hidden, or it would cover the upper rail, and the tabs of the index.
 */
internal fun systemBarsShown(
    barsVisible: Boolean,
    practicing: Boolean,
    searching: Boolean,
    indexOpen: Boolean,
    shape: WindowShape,
): Boolean {
    val overRails = statusBarOverCoverRails && readerChrome(shape) == ReaderChrome.COVER_RAILS
    return searching || (!overRails && (indexOpen || (barsVisible && !practicing)))
}

/**
 * Skips drawing the page while [search] covers it: on one pane, results, a message or the progress fill the screen
 * with opaque backgrounds ([coversPage]). On two panes the search keeps to the right one and the page is always
 * drawn beside it. Under a scrolling result list the page was otherwise drawn again on every frame, and
 * its texts held places in the GPU's glyph cache that the Quran text of the results needed. The state is read while
 * drawing, so the page shows again in the very frame the search shows its scrim or closes.
 */
private fun Modifier.hiddenUnder(
    search: OpenSearch?,
    shape: WindowShape,
): Modifier = drawWithContent { if (search?.state?.value?.coversPage(shape) != true) drawContent() }

/**
 * Takes the page and the bars out of the accessibility tree while [search] is open, so TalkBack and VoiceOver
 * cannot move to them. The search is drawn over them in the same window, not in a dialog, so nothing else stops
 * a screen reader there, and the search takes their touches ([ReaderSearch]) whether its scrim or its results show.
 */
private fun Modifier.silentUnder(search: OpenSearch?): Modifier = if (search == null) this else clearAndSetSemantics {}

/** Koin bindings of the reader feature. */
val readerModule: Module =
    module {
        includes(packModule)
        single { ReaderPages(get(), get()) }
        single { OpenPage() }
        // Observed once, with the pages' creation, as PackImageCache is.
        single { TajweedIndex() }
        single { TajweedDownload(IndexedTajweedFiles(get(), get<TajweedIndex>()::digests)) }
        single { TajweedPages(get(), get()).also { pages -> get<MemoryPressure>().observe { pages.trim() } } }
        factory { LinkTargets(get(), get(), get()) }
        viewModel {
            ReaderViewModel(
                mushaf = get(),
                bookmarks = get(),
                saved = get(),
                settings = get(),
                history = get(),
                hifz = get(),
                similar = get(),
                logger = get(),
                pages = get(),
                openPage = get(),
            )
        }
    }

/** Drawer gestures can start only on an unobstructed reader. A visible overlay pauses timed practice. */
private class ReaderOverlays(
    private val searching: Boolean,
    private val drawerOpen: Boolean,
    selection: PageSelection?,
    sheet: Boolean,
) {
    val obscured = searching || drawerOpen || selection != null || sheet

    /** Nothing but the page: no memorization, nothing that plays, moves or listens ([busy]), nothing over it. */
    fun plainReading(
        practicing: Boolean,
        busy: Boolean,
        popups: ReaderPopups,
    ) = !practicing && !busy && !obscured && !popups.any

    fun drawerGestures(
        bars: Boolean,
        practicing: Boolean,
    ) = drawerOpen || (bars && !searching && !practicing)
}
