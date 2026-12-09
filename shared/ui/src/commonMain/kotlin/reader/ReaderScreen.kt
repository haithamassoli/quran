package io.github.haithamassoli44.quran.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.Mushaf
import io.github.haithamassoli44.quran.data.pack.PackFont
import io.github.haithamassoli44.quran.ui.designsystem.theme.QuranThemeTokens
import io.github.haithamassoli44.quran.ui.index.IndexDrawerContent
import io.github.haithamassoli44.quran.ui.pack.PackImageCache
import io.github.haithamassoli44.quran.ui.pack.PageOrnaments
import io.github.haithamassoli44.quran.ui.pack.packModule
import io.github.haithamassoli44.quran.ui.pack.rememberPackFont
import io.github.haithamassoli44.quran.ui.reader.rendering.PageHit
import io.github.haithamassoli44.quran.ui.study.AyahActionsSheet
import io.github.haithamassoli44.quran.ui.study.StudyPanelSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module

/**
 * The mushaf reader: a right-to-left pager over the 604 pages drawn the way the Ayah app draws them, with
 * the top/bottom bars toggled by a tap, the index drawer ([io.github.haithamassoli44.quran.ui.index.IndexDrawerContent])
 * opening from the right edge, and the study sheets
 * ([io.github.haithamassoli44.quran.ui.study.AyahActionsSheet], [io.github.haithamassoli44.quran.ui.study.StudyPanelSheet])
 * opening on long-press.
 *
 * @param initialPage page to open; `null` opens the last read page (or page 1).
 */
@Composable
fun ReaderScreen(
    initialPage: Int?,
    onOpenSettings: () -> Unit,
    onOpenTafsir: (AyahKey) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = koinViewModel<ReaderViewModel> { parametersOf(initialPage) }
    val startPage by viewModel.startPage.collectAsStateWithLifecycle()

    // The app shows the reader only once the data pack is ready; until the last read page has been read, which
    // takes a moment, the empty page background stands in.
    Box(modifier.fillMaxSize().background(QuranThemeTokens.colors.quranBackground)) {
        startPage?.let { Reader(viewModel, it, onOpenSettings, onOpenTafsir) }
    }
}

@Composable
private fun Reader(
    viewModel: ReaderViewModel,
    startPage: Int,
    onOpenSettings: () -> Unit,
    onOpenTafsir: (AyahKey) -> Unit,
) {
    val images = koinInject<PackImageCache>()
    val logger = koinInject<Logger>()
    val barsVisible by viewModel.barsVisible.collectAsStateWithLifecycle()
    val showSections by viewModel.topicSections.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val bookmarkColors by viewModel.bookmarkColors.collectAsStateWithLifecycle()
    val pageGuide by viewModel.pageGuide.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(initialPage = startPage - 1) { Mushaf.PAGE_COUNT }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val ornaments = rememberOrnaments(images, QuranThemeTokens.colors.isDark, logger)
    val numbersFont = rememberPackFont(PackFont.QURAN_NUMBERS)

    LaunchedEffect(pagerState) { snapshotFlow { pagerState.settledPage }.collect { viewModel.onPageSettled(it + 1) } }
    SystemBarsVisibilityEffect(visible = barsVisible)

    // Every caller jumps (the index, a bookmark, the page slider); turning pages goes through the pager alone.
    val navigateToPage: (Int) -> Unit = { page ->
        viewModel.onJump(page)
        scope.launch { pagerState.scrollToPage(page - 1) }
    }

    IndexDrawerHost(
        drawerState = drawerState,
        gesturesEnabled = barsVisible || drawerState.isOpen,
        drawerContent = {
            IndexDrawerContent(
                currentPage = pagerState.currentPage + 1,
                onNavigateToPage = { page ->
                    navigateToPage(page)
                    scope.launch { drawerState.close() }
                },
            )
        },
    ) {
        Box(Modifier.fillMaxSize()) {
            MushafPager(
                state = pagerState,
                viewModel = viewModel,
                images = images,
                ornaments = ornaments,
                numbersFont = numbersFont,
                showSections = showSections,
                bookmarkColors = bookmarkColors,
                selection = selection,
                onTap = viewModel::toggleBars,
                onLongPress = { target ->
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.select(target)
                },
                logger = logger,
            )
            ReaderTopBar(
                visible = barsVisible,
                onOpenIndex = { scope.launch { drawerState.open() } },
                onOpenSettings = onOpenSettings,
                modifier = Modifier.align(Alignment.TopCenter),
            )
            ReaderBottomBar(
                visible = barsVisible,
                currentPage = { pagerState.currentPage + 1 },
                guide = pageGuide,
                onNavigateToPage = navigateToPage,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    selection?.let { current ->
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

/** The ornaments of the current theme; `null` until decoded (or when they cannot be). */
@Composable
private fun rememberOrnaments(
    images: PackImageCache,
    night: Boolean,
    logger: Logger,
): PageOrnaments? {
    val ornaments by produceState<PageOrnaments?>(null, images, night) {
        value =
            try {
                images.ornaments(night)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.e(e) { "Could not decode the page ornaments" }
                null
            }
    }
    return ornaments
}

/** Koin bindings of the reader feature. */
val readerModule: Module =
    module {
        includes(packModule)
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
