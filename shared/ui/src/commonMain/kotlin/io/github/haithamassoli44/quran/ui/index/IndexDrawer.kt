package io.github.haithamassoli44.quran.ui.index

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Content of the index drawer (الفهرس) in the Ayah style: segmented control السور / الأرباع, juz section
 * headers, surah rows with a circular number badge (filled for the surah of [currentPage]), quarter rows.
 * The host ([io.github.haithamassoli44.quran.ui.reader.ReaderScreen]) owns the drawer container itself.
 */
@Composable
fun IndexDrawerContent(
    currentPage: Int,
    onNavigateToPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    TODO("index agent")
}

/** Koin bindings of the index feature. */
val indexModule: Module = module { }
