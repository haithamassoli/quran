package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkPlacement
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkRepository
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.ui.bookmarks.lastPlaced
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.navigation.AppShortcut
import com.haithamassoli.aywabayan.ui.navigation.AppShortcuts
import kotlinx.coroutines.flow.first
import org.koin.compose.koinInject

/**
 * What an icon shortcut asks of the memorization's sheets: [tool] open, or none when the shortcut leads somewhere a
 * sheet would cover. A class, not a data class: the same request twice must reach [PracticeChrome] twice.
 */
internal class PracticeSheetRequest(
    val tool: PracticeTool?,
)

/** Where the bookmark placed last leads: its [page], and its [placement] on the ayah or on a tafsir of it. */
internal class BookmarkTarget(
    val page: Int,
    val placement: BookmarkPlacement,
)

/**
 * Finds the bookmark placed last for its icon shortcut, when the shortcut opens rather than when it was published:
 * it always leads where the bookmark is now.
 */
internal class LastBookmark(
    private val bookmarks: BookmarkRepository,
    private val mushaf: MushafRepository,
    private val logger: Logger,
) {
    /** `null` when no bookmark is placed, or when its page cannot be read. */
    suspend fun find(): BookmarkTarget? {
        val placement =
            logger.loadOrNull("the bookmarks") {
                bookmarks.bookmarks
                    .first()
                    .lastPlaced()
                    ?.placement
            }
        val page = placement?.let { logger.loadOrNull("the page of ${it.key}") { mushaf.pageOf(it.key) } }
        return if (placement != null && page != null) BookmarkTarget(page, placement) else null
    }
}

/**
 * Takes the icon shortcuts that belong to the reader ([AppShortcuts]) once it is on screen: the navigation has
 * already closed the screens over it. [open] runs before the request is consumed, so a new request made meanwhile is
 * not lost, and its own work is not cancelled by the consumption.
 */
@Composable
internal fun ReaderShortcutEffect(open: suspend (AppShortcut, BookmarkTarget?) -> Unit) {
    val shortcut by AppShortcuts.request.collectAsStateWithLifecycle()
    val lastBookmark = koinInject<LastBookmark>()
    val currentOpen by rememberUpdatedState(open)
    LaunchedEffect(shortcut) {
        val chosen = shortcut?.takeUnless { it == AppShortcut.LISTEN } ?: return@LaunchedEffect
        val bookmark = if (chosen == AppShortcut.BOOKMARK) lastBookmark.find() else null
        currentOpen(chosen, bookmark)
        AppShortcuts.consume(chosen)
    }
}

/**
 * Opens an icon shortcut on the reader. What the reader had open over the page (the drawer, the display sheet, a
 * sheet of the memorization; the reader clears a long press's sheet itself) closes first: it would cover where the
 * shortcut leads.
 *
 * - «بحث» opens the search, over the memorization too, as its own button does.
 * - «ورد اليوم» enters memorization with the plan open, ending a recitation or a scroll as the mode menu does: the
 *   memorization's controls take the place of theirs.
 * - The last bookmark opens its page, showing its ayah as a search hit does, or the tafsir it marks.
 */
internal class ReaderShortcutTarget(
    private val panels: ReaderPanels,
    private val drawerState: DrawerState,
    private val sessions: ReaderSessions,
    private val navigateToPage: (Int) -> Unit,
    private val onOpenTafsir: (AyahKey, String?, String?) -> Unit,
) {
    /** @param showFoundAyah shows an ayah as a search hit does, on its page. */
    suspend fun open(
        shortcut: AppShortcut,
        bookmark: BookmarkTarget?,
        showFoundAyah: (page: Int, ayah: AyahKey) -> Unit,
    ) {
        panels.display = false
        drawerState.snapTo(DrawerValue.Closed)
        when (shortcut) {
            AppShortcut.SEARCH -> {
                closePracticeSheets()
                panels.searching = true
            }

            AppShortcut.DAILY -> {
                panels.searching = false
                sessions.endAll()
                panels.practicing = true
                panels.sheetRequest = PracticeSheetRequest(PracticeTool.DAILY)
            }

            AppShortcut.BOOKMARK -> {
                if (bookmark != null) openBookmark(bookmark, showFoundAyah)
            }

            AppShortcut.LISTEN -> {
                Unit
            }
        }
    }

    private fun openBookmark(
        bookmark: BookmarkTarget,
        showFoundAyah: (page: Int, ayah: AyahKey) -> Unit,
    ) {
        closePracticeSheets()
        panels.searching = false
        val placement = bookmark.placement
        val source = placement.source
        // As a search hit: the ayah shows first, then the page turns to it.
        if (source == null) showFoundAyah(bookmark.page, placement.key)
        navigateToPage(bookmark.page)
        if (source != null) onOpenTafsir(placement.key, source, null)
    }

    private fun closePracticeSheets() {
        if (panels.practicing) panels.sheetRequest = PracticeSheetRequest(tool = null)
    }
}
