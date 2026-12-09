package io.github.haithamassoli44.quran.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.haithamassoli44.quran.core.AyahKey
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * The mushaf reader: a right-to-left pager over the 604 pages drawn the way the Ayah app draws them, with
 * the top/bottom bars toggled by a tap, the index drawer ([io.github.haithamassoli44.quran.ui.index.IndexDrawerContent])
 * opening from the right edge, and the study sheets
 * ([io.github.haithamassoli44.quran.ui.study.AyahActionsSheet], [io.github.haithamassoli44.quran.ui.study.WordStudySheet])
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
    TODO("reader agent")
}

/** Koin bindings of the reader feature. */
val readerModule: Module = module { }
