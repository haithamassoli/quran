package com.haithamassoli.aywabayan.ui.index

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.safeSides
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/**
 * Content of the index drawer (الفهرس) with connected buttons for السور / الأرباع, juz section
 * headers, surah rows with a circular number badge (filled for the surah of the [currentPage]), quarter rows,
 * and tabs at the top for the index, bookmarks, favorites and notes. Tapping a row calls [onNavigateToPage].
 *
 * The drawer stays composed while it is closed, so that its list already shows the current surah when it opens.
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
    modifier: Modifier = Modifier,
) {
    val viewModel = koinViewModel<IndexViewModel>()
    val latestCurrentPage by rememberUpdatedState(currentPage)
    LaunchedEffect(viewModel) { snapshotFlow { latestCurrentPage() }.collect(viewModel::showPage) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(IndexTab.SURAHS) }
    // The quarter titles are Quran text; until the pack font has loaded they use the default font.
    val quranFont = rememberPackFont(PackFont.HAFS) ?: FontFamily.Default

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
        IndexTabs(selected = tab, onSelect = { tab = it })
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    // The drawer reaches only the right edge, where the iPhone Duo's cover screen has its sensor housing.
                    .windowInsetsPadding(WindowInsets.safeSides.only(WindowInsetsSides.Right))
                    .fadesInOn(tab),
        ) {
            when (tab) {
                IndexTab.SURAHS -> {
                    IndexTabContent(state, quranFont, onNavigateToPage)
                }

                IndexTab.FAVORITES, IndexTab.NOTES -> {
                    androidx.compose.runtime.key(tab) {
                        SavedList(tab, onNavigateToPage)
                    }
                }

                IndexTab.BOOKMARKS -> {
                    BookmarksTabContent(
                        state = state,
                        onNavigateToPage = onNavigateToPage,
                        onDelete = viewModel::deleteBookmark,
                        onSave = viewModel::saveBookmark,
                        onDeleteRecent = viewModel::deleteRecent,
                    )
                }
            }
        }
    }
}

/** Koin bindings of the index feature. */
val indexModule: Module =
    module {
        viewModelOf(::IndexViewModel)
    }
