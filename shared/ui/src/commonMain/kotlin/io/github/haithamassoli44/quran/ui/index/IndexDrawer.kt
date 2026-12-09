package io.github.haithamassoli44.quran.ui.index

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.haithamassoli44.quran.data.pack.PackFont
import io.github.haithamassoli44.quran.ui.pack.rememberPackFont
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/**
 * Content of the index drawer (الفهرس) in the Ayah style: segmented control السور / الأرباع, juz section
 * headers, surah rows with a circular number badge (filled for the surah of [currentPage]), quarter rows, and
 * the bottom navigation between the surah index and the bookmarks (الفواصل) with the last places read. Tapping a
 * row calls [onNavigateToPage].
 *
 * The host ([io.github.haithamassoli44.quran.ui.reader.ReaderScreen]) owns the drawer container itself. This
 * content draws behind the status and navigation bars and pads itself for them, so the container should not
 * add window insets of its own.
 */
@Composable
fun IndexDrawerContent(
    currentPage: Int,
    onNavigateToPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = koinViewModel<IndexViewModel>()
    LaunchedEffect(viewModel, currentPage) { viewModel.showPage(currentPage) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(IndexTab.SURAHS) }
    // The quarter titles are Quran text; until the pack font has loaded they use the default font.
    val quranFont = rememberPackFont(PackFont.HAFS) ?: FontFamily.Default

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                IndexTab.SURAHS -> {
                    IndexTabContent(state, quranFont, onNavigateToPage)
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
        IndexBottomBar(selected = tab, onSelect = { tab = it })
    }
}

/** Koin bindings of the index feature. */
val indexModule: Module =
    module {
        viewModelOf(::IndexViewModel)
    }
