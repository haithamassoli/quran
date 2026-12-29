package com.haithamassoli.aywabayan.ui.index

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberQuranFont
import com.haithamassoli.aywabayan.ui.reader.stableNavigationBars
import com.haithamassoli.aywabayan.ui.reader.stableStatusBars
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/**
 * Content of the index drawer (الفهرس) with connected buttons for السور / الأرباع, juz section
 * headers, surah rows with a circular number badge (filled for the surah of the [currentPage]), quarter rows,
 * and tabs for the index, bookmarks, favorites, notes and highlights. Tapping a row calls [onNavigateToPage], or
 * [onOpenTafsir] for a mark on a tafsir, with the page of its ayah, and the annotation for a highlight.
 * The button at the end of a surah's row calls [onOpenSurahInfo] with the number of that surah.
 *
 * The tabs are at the top on a phone held upright ([IndexTabs]) and a rail at the right edge on wide and short
 * windows ([IndexTabRail], [indexTabsAtSide]), next to the lists. The tab chosen stays when the window changes
 * between the two, as when a folding phone opens.
 *
 * The drawer stays composed while it is closed, from shortly after the first page is drawn
 * ([com.haithamassoli.aywabayan.ui.reader.IndexDrawerHost]), so that its list already shows the current surah when it
 * opens.
 * [currentPage] is therefore read in an effect, never in composition: turning a page reaches the view model
 * without recomposing the hidden drawer.
 *
 * The host ([com.haithamassoli.aywabayan.ui.reader.ReaderScreen]) owns the drawer container itself. This
 * content draws behind the status and navigation bars and pads itself for them, so the container should not
 * add window insets of its own.
 */
@Composable
fun IndexDrawerContent(
    currentPage: () -> Int,
    onNavigateToPage: (Int) -> Unit,
    onOpenTafsir: (page: Int, ayah: AyahKey, source: String, annotation: String?) -> Unit,
    onOpenSurahInfo: (surah: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = koinViewModel<IndexViewModel>()
    val latestCurrentPage by rememberUpdatedState(currentPage)
    LaunchedEffect(viewModel) { snapshotFlow { latestCurrentPage() }.collect(viewModel::showPage) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(IndexTab.SURAHS) }
    // The quarter titles are Quran text; until the pack font has loaded they use the default font.
    val quranFont = rememberQuranFont()

    val shape = LocalWindowShape.current
    val atSide = indexTabsAtSide(shape)

    // One tree for both layouts, the lists always in the same place in it: when a folding phone opens or closes,
    // the lists keep their scroll position and the السور / الأرباع switch its choice.
    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
        if (!atSide) IndexTabs(selected = tab, onSelect = { tab = it })
        // The rail at the right edge whatever the ambient direction: that edge is the screen's, where the drawer lies.
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.Absolute.Left) {
            val lists = Modifier.weight(1f).fillMaxHeight()
            val besideRail = AyWaBayanThemeTokens.colors.groupedBackground
            // Kept while the reader hides the bars, so that the lists do not move as they come and go.
            val statusBars = WindowInsets.stableStatusBars
            val navigationBars = WindowInsets.stableNavigationBars
            TabLists(
                tab,
                state,
                quranFont,
                viewModel,
                onNavigateToPage,
                onOpenTafsir,
                onOpenSurahInfo,
                if (atSide) {
                    lists.besideRail(shape, besideRail, statusBars, navigationBars)
                } else {
                    lists.windowInsetsPadding(navigationBars)
                },
            )
            if (atSide) {
                Column(Modifier.fillMaxHeight()) {
                    Spacer(Modifier.height(railTop(shape)))
                    IndexTabRail(tab, { tab = it }, railSides(shape), Modifier.weight(1f))
                }
            }
        }
    }
}

/** Beside the rail the lists pad for the status bar themselves, which the tabs at the top do on a phone. */
private fun Modifier.besideRail(
    shape: WindowShape,
    color: Color,
    statusBars: WindowInsets,
    navigationBars: WindowInsets,
): Modifier =
    background(color)
        .windowInsetsPadding(statusBars)
        .windowInsetsPadding(navigationBars.only(listSides(shape)))

@Composable
private fun TabLists(
    tab: IndexTab,
    state: IndexUiState,
    quranFont: FontFamily,
    viewModel: IndexViewModel,
    onNavigateToPage: (Int) -> Unit,
    onOpenTafsir: (page: Int, ayah: AyahKey, source: String, annotation: String?) -> Unit,
    onOpenSurahInfo: (surah: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val openMark: (Int, AyahKey, String) -> Unit = { page, ayah, source -> onOpenTafsir(page, ayah, source, null) }
    // The filter and the order of a list last while the reader looks at the other one.
    val kept = rememberSaveableStateHolder()
    Box(modifier.fadesInOn(tab)) {
        when (tab) {
            IndexTab.SURAHS -> {
                IndexTabContent(state, quranFont, onNavigateToPage, onOpenSurahInfo)
            }

            IndexTab.FAVORITES -> {
                FavoritesList(onNavigateToPage, onOpenTafsir)
            }

            IndexTab.NOTES -> {
                kept.SaveableStateProvider(tab.name) { NotesList(onNavigateToPage, onOpenTafsir) }
            }

            IndexTab.ANNOTATIONS -> {
                kept.SaveableStateProvider(tab.name) { AnnotationsList(onOpenTafsir) }
            }

            IndexTab.BOOKMARKS -> {
                BookmarksTabContent(
                    state = state,
                    onNavigateToPage = onNavigateToPage,
                    onOpenTafsir = openMark,
                    onDelete = viewModel::deleteBookmark,
                    onSave = viewModel::saveBookmark,
                    onDeleteRecent = viewModel::deleteRecent,
                )
            }
        }
    }
}

/** The tabs become a rail at the side wherever the reader's bars do: on wide windows and on short ones. */
internal fun indexTabsAtSide(shape: WindowShape): Boolean = shape.sideBars

/**
 * The navigation bar's sides the lists pad for beside the rail: the bottom, and the left only while the drawer can
 * reach the left edge. On two panes it ends at the spine, and the bar of a phone on its side at the left edge is
 * the page's business. The rail pads the right side.
 */
internal fun listSides(shape: WindowShape): WindowInsetsSides =
    if (shape.twoPanes) WindowInsetsSides.Bottom else WindowInsetsSides.Bottom + WindowInsetsSides.Left

/** Koin bindings of the index feature. */
val indexModule: Module =
    module {
        viewModelOf(::IndexViewModel)
    }
