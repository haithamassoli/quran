package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry
import com.haithamassoli.aywabayan.ui.reader.rendering.ReaderPage
import com.haithamassoli.aywabayan.ui.reader.rendering.followedArea
import com.haithamassoli.aywabayan.ui.reader.rendering.followedBox
import kotlinx.coroutines.flow.first

/**
 * An [ayah] of [page] a search result or a link opened: scrolled to once in each size of the page, as the window that
 * is turned lays it out anew, and not again when the reader comes back to the page.
 */
internal class OpenedAyah(
    val page: Int,
    val ayah: AyahKey,
) {
    var shownIn: PageGeometry? = null
}

@Composable
internal fun rememberOpenedAyah(found: PageSelection?): OpenedAyah? =
    remember(found) { found?.let { OpenedAyah(it.page, it.hit.ayah) } }

/**
 * Brings the first line of the [opened] ayah into view with [show], once the page is on screen and at rest: on a phone
 * on its side the page is taller than the window, and would open on its top with the ayah out of sight.
 */
@Composable
internal fun RevealOpened(
    page: ReaderPage?,
    opened: OpenedAyah?,
    geometry: PageGeometry,
    reveal: () -> Boolean,
    show: suspend (Rect) -> Unit,
) {
    val revealNow by rememberUpdatedState(reveal)
    val currentShow by rememberUpdatedState(show)
    LaunchedEffect(page, opened, geometry) {
        if (page == null || opened == null || opened.shownIn == geometry) return@LaunchedEffect
        val word =
            page.page.lines
                .firstNotNullOfOrNull { line -> line.words.firstOrNull { it.word.ayah == opened.ayah } }
        val box = page.page.followedBox(word?.word) ?: return@LaunchedEffect
        snapshotFlow { revealNow() }.first { it }
        currentShow(geometry.followedArea(box))
        opened.shownIn = geometry
    }
}
