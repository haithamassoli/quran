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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.data.settings.PageMode
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.index.IndexDrawerContent
import com.haithamassoli.aywabayan.ui.pack.PackImageCache
import com.haithamassoli.aywabayan.ui.pack.PageOrnaments
import com.haithamassoli.aywabayan.ui.pack.packModule
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGuide
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import com.haithamassoli.aywabayan.ui.search.ReaderSearch
import com.haithamassoli.aywabayan.ui.search.SearchHit
import com.haithamassoli.aywabayan.ui.search.SearchUiState
import com.haithamassoli.aywabayan.ui.search.SearchViewModel
import com.haithamassoli.aywabayan.ui.search.coversPage
import com.haithamassoli.aywabayan.ui.study.AyahActionsSheet
import com.haithamassoli.aywabayan.ui.study.StudyPanelSheet
import com.haithamassoli.aywabayan.ui.study.TafsirReading
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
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
    val images = koinInject<PackImageCache>()
    val logger = koinInject<Logger>()
    val pageMode by viewModel.pageMode.collectAsStateWithLifecycle()
    // The tafsir mode keeps the bars: its pages scroll, and a tap on them does not hide the bars.
    var practicing by rememberSaveable { mutableStateOf(false) }
    val mode = ReaderMode.current(pageMode, practicing)
    val tafsirMode = mode == ReaderMode.TAFSIR
    val barsVisible = viewModel.barsVisible.collectAsStateWithLifecycle().value || tafsirMode
    ReaderAwake(viewModel.keepAwake)
    val showSections by viewModel.topicSections.collectAsStateWithLifecycle()
    val longPressed by viewModel.selection.collectAsStateWithLifecycle()
    val foundAyah by viewModel.foundAyah.collectAsStateWithLifecycle()
    // The page highlights the long-pressed ayah while its sheet is open, else the ayah a search result opened.
    val selection = longPressed ?: foundAyah
    val bookmarkColors by viewModel.bookmarkColors.collectAsStateWithLifecycle()
    val pageGuide by viewModel.pageGuide.collectAsStateWithLifecycle()
    val vertical by viewModel.verticalScroll.collectAsStateWithLifecycle()
    val position = rememberReaderPosition(startPage, vertical, tafsirMode, practicing, viewModel::onPageSettled)
    val practice = if (practicing) rememberPractice(viewModel, position) else null
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    // Only the mushaf page draws these: the tafsir mode would decode about 12 MB of ornaments for nothing.
    val ornaments = rememberOrnaments(images, AyWaBayanThemeTokens.colors.isDark, enabled = !tafsirMode, logger)
    val numbersFont = if (tafsirMode) null else rememberPackFont(PackFont.QURAN_NUMBERS)
    var searching by rememberSaveable { mutableStateOf(false) }
    val search = openSearch(searching)
    val overlays = ReaderOverlays(searching, drawerState.isOpen, longPressed)
    // Remembered: a new lambda on each recomposition of the reader would make a new draw modifier, and that redraws
    // the whole page under it.
    val pageUnderSearch = remember(search) { Modifier.fillMaxSize().hiddenUnder(search) }
    val behindSearch = remember(search) { Modifier.fillMaxSize().silentUnder(search) }

    // The search shows the status bar even when the bars had hidden themselves just before it opened.
    // Memorization is full screen: only its own bar stays, the top bar and the system bars give the page room.
    SystemBarsVisibilityEffect(visible = (barsVisible && !practicing) || searching)

    // Every caller jumps (the index, a bookmark, the page slider); turning pages goes through the pager alone.
    val navigateToPage: (Int) -> Unit = { page ->
        viewModel.onJump(page)
        scope.launch { position.jump(page - 1) }
    }

    val openSearchHit: (SearchHit) -> Unit = { hit ->
        searching = false
        if (hit is SearchHit.Ayah) viewModel.showFoundAyah(hit.page, hit.ayah.key)
        navigateToPage(hit.page)
    }
    ReaderBack(searching, practicing, { searching = false }, { practicing = false })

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
                Box(if (practicing) pageUnderSearch.padding(practiceContentPadding()) else pageUnderSearch) {
                    if (tafsirMode) {
                        TafsirReading(
                            pagerState = position.pager,
                            selectedAyah = selection?.hit?.ayah,
                            foundAyah = foundAyah?.hit?.ayah,
                            contentPadding = readerContentPadding(),
                            onLongPressAyah = { page, ayah ->
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.select(PageSelection(page, PageHit.Ayah(ayah)))
                            },
                            onOpenPicker = onOpenTafsirPicker,
                        )
                    } else {
                        MushafPager(
                            position = position,
                            pages = viewModel.pages,
                            images = images,
                            ornaments = ornaments,
                            numbersFont = numbersFont,
                            showSections = showSections,
                            tajweed = mode == ReaderMode.TAJWEED,
                            practice = practice,
                            bookmarkColors = bookmarkColors,
                            selection = selection,
                            onTap = viewModel::toggleBars,
                            onLongPress = { target ->
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.select(target)
                            },
                            logger = logger,
                        )
                    }
                }
                ReaderControls(
                    barsVisible,
                    mode,
                    practice,
                    position,
                    pageGuide,
                    volumeButtons = viewModel.volumeButtons.collectAsStateWithLifecycle().value,
                    obscured = overlays.obscured,
                    openIndex = { scope.launch { drawerState.open() } },
                    openSearch = { searching = true },
                    onOpenSettings,
                    onOpenTafsirPicker,
                    onOpenListening,
                    viewModel::setPageMode,
                    togglePractice = { practicing = !practicing },
                    navigateToPage,
                )
            }
            if (search != null) {
                ReaderSearch(
                    viewModel = search.viewModel,
                    state = { search.state.value },
                    onClose = { searching = false },
                    onOpen = openSearchHit,
                )
            }
        }
    }

    longPressed?.let { current ->
        val openTafsir: (AyahKey) -> Unit = { key ->
            viewModel.clearSelection()
            onOpenTafsir(key)
        }
        when (val hit = current.hit) {
            is PageHit.Word -> {
                StudyPanelSheet(
                    word = hit.word,
                    page = current.page,
                    onDismiss = viewModel::clearSelection,
                )
            }

            is PageHit.Ayah -> {
                AyahActionsSheet(
                    hit.ayah,
                    onDismiss = viewModel::clearSelection,
                    onOpenTafsir = openTafsir,
                )
            }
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
 * Room above and below the tafsir list for the bars, which stay over it: the status bar and the top bar, the
 * bottom bar and the navigation bar, and a gap so the last card does not touch the bar.
 */
@Composable
private fun readerContentPadding(): PaddingValues {
    val density = LocalDensity.current
    val top = with(density) { WindowInsets.stableStatusBars.getTop(this).toDp() }
    val bottom = with(density) { WindowInsets.stableNavigationBars.getBottom(this).toDp() }
    return PaddingValues(top = top + BarHeight, bottom = bottom + BarHeight + 16.dp)
}

/**
 * Room under the memorization page for its bar, which never hides. The top is free: the mode is full screen, so
 * the page sits where it sits while reading, and only shrinks if the bar would cover it.
 */
@Composable
private fun practiceContentPadding(): PaddingValues {
    val bottom = with(LocalDensity.current) { WindowInsets.stableNavigationBars.getBottom(this).toDp() }
    return PaddingValues(bottom = bottom + BarHeight)
}

/**
 * The ornaments of the current theme; `null` until decoded (or when they cannot be). Nothing is decoded while not
 * [enabled]; ornaments decoded before stay, so the mushaf page has them at once when it comes back, unless the
 * theme changed meanwhile: they are kept with the theme they were decoded for, and those of the other theme are
 * never returned (the page draws without ornaments until the new set is decoded, not with the wrong colours).
 */
@Composable
private fun rememberOrnaments(
    images: PackImageCache,
    night: Boolean,
    enabled: Boolean,
    logger: Logger,
): PageOrnaments? {
    val decoded by produceState<Pair<Boolean, PageOrnaments?>?>(null, images, night, enabled) {
        if (!enabled) return@produceState
        val loaded =
            try {
                images.ornaments(night)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.e(e) { "Could not decode the page ornaments" }
                null
            }
        value = night to loaded
    }
    return decoded?.takeIf { (decodedNight, _) -> decodedNight == night }?.second
}

/** Koin bindings of the reader feature. */
val readerModule: Module =
    module {
        includes(packModule)
        single { TajweedPages(get()) }
        viewModel { params ->
            ReaderViewModel(
                initialPage = params.getOrNull<Int>(),
                mushaf = get(),
                bookmarks = get(),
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
    openIndex: () -> Unit,
    openSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTafsirPicker: () -> Unit,
    onOpenListening: () -> Unit,
    setPageMode: (PageMode) -> Unit,
    togglePractice: () -> Unit,
    navigateToPage: (Int) -> Unit,
) {
    val select: (ReaderMode) -> Unit = { choice ->
        when (choice) {
            ReaderMode.TAFSIR -> setPageMode(PageMode.TAFSIR)
            ReaderMode.TAJWEED -> setPageMode(PageMode.TAJWEED)
            ReaderMode.READING -> setPageMode(PageMode.READING)
            ReaderMode.PRACTICE -> togglePractice()
            ReaderMode.LISTENING -> onOpenListening()
        }
    }
    ReaderTopBar(
        visible = barsVisible && practice == null,
        onOpenIndex = openIndex,
        onOpenSearch = openSearch,
        onOpenSettings = onOpenSettings,
        modifier = Modifier.align(Alignment.TopCenter),
        title = { ModeTitle(mode, onOpenTafsirPicker, select) { position.autoScroll?.stop() } },
    )
    if (practice != null) {
        PracticeBar(
            practice,
            paused = obscured || position.moving,
            volumeButtons = volumeButtons,
            navigateToPage,
            PracticeExits(openIndex, onOpenSettings, exit = togglePractice),
            Modifier.align(Alignment.BottomCenter),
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
            autoScroll = position.autoScroll,
            guide = pageGuide,
            onNavigateToPage = navigateToPage,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun ReaderBack(
    searching: Boolean,
    practicing: Boolean,
    closeSearch: () -> Unit,
    exit: () -> Unit,
) {
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = searching || practicing,
        onBackCompleted = if (searching) closeSearch else exit,
    )
}

/** Drawer gestures can start only on an unobstructed reader. A visible overlay pauses timed practice. */
private class ReaderOverlays(
    private val searching: Boolean,
    private val drawerOpen: Boolean,
    selection: PageSelection?,
) {
    val obscured = searching || drawerOpen || selection != null

    fun drawerGestures(
        bars: Boolean,
        practicing: Boolean,
    ) = drawerOpen || (bars && !searching && !practicing)
}
