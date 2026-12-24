package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.placement
import com.haithamassoli.aywabayan.data.bookmarks.Bookmark
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkRepository
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.ui.bookmarks.lastPlaced
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.navigation.AppLink
import com.haithamassoli.aywabayan.ui.navigation.AppShortcut
import com.haithamassoli.aywabayan.ui.navigation.AppShortcuts
import com.haithamassoli.aywabayan.ui.navigation.AyahLink
import com.haithamassoli.aywabayan.ui.navigation.BookmarkLink
import com.haithamassoli.aywabayan.ui.navigation.CompareLink
import com.haithamassoli.aywabayan.ui.navigation.SessionLink
import com.haithamassoli.aywabayan.ui.navigation.WeakSpotsLink
import kotlinx.coroutines.flow.first
import org.koin.compose.koinInject

/**
 * What an icon shortcut asks of the memorization's sheets: [tool] open, or none when the shortcut leads somewhere a
 * sheet would cover. A class, not a data class: the same request twice must reach [PracticeChrome] twice.
 */
internal class PracticeSheetRequest(
    val tool: PracticeTool?,
    /** The ayah to show beside those that resemble it. */
    val compare: AyahKey? = null,
)

/** Where a link leads in the mushaf: the [page], and the ayah [key] on it or its tafsir [source]. */
internal class LinkTarget(
    val page: Int,
    val key: AyahKey,
    val source: String? = null,
)

/**
 * Finds the ayah a link leads to when it opens, rather than when the shortcut or the widget was drawn: a bookmark
 * always leads where it is now.
 */
internal class LinkTargets(
    private val bookmarks: BookmarkRepository,
    private val mushaf: MushafRepository,
    private val logger: Logger,
) {
    /** `null` for a link to no ayah, a bookmark that marks none any more, or a page that cannot be read. */
    suspend fun find(link: AppLink): LinkTarget? =
        when (link) {
            is AyahLink -> target(link.ayah)
            is BookmarkLink -> bookmark { list -> list.firstOrNull { it.id == link.bookmark } }
            AppShortcut.BOOKMARK -> bookmark { it.lastPlaced() }
            is CompareLink -> target(link.ayah)
            is AppShortcut, is SessionLink, WeakSpotsLink -> null
        }

    private suspend fun bookmark(choose: (List<Bookmark>) -> Bookmark?): LinkTarget? =
        logger
            .loadOrNull("the bookmarks") { choose(bookmarks.bookmarks.first())?.placement }
            ?.let { target(it.key, it.source) }

    private suspend fun target(
        key: AyahKey,
        source: String? = null,
    ): LinkTarget? = logger.loadOrNull("the page of $key") { mushaf.pageOf(key) }?.let { LinkTarget(it, key, source) }
}

/**
 * Takes the links that belong to the reader ([AppShortcuts]) once it is on screen: the navigation has already closed
 * the screens over it. [open] runs before the request is consumed, so a new request made meanwhile is not lost, and
 * its own work is not cancelled by the consumption.
 */
@Composable
internal fun ReaderShortcutEffect(open: suspend (AppLink, LinkTarget?) -> Unit) {
    val link by AppShortcuts.request.collectAsStateWithLifecycle()
    val targets = koinInject<LinkTargets>()
    val currentOpen by rememberUpdatedState(open)
    LaunchedEffect(link) {
        val chosen = link?.takeUnless { it == AppShortcut.LISTEN || it == AppShortcut.DAILY } ?: return@LaunchedEffect
        currentOpen(chosen, targets.find(chosen))
        AppShortcuts.consume(chosen)
    }
}

/**
 * Opens an icon shortcut or a widget's link on the reader. What the reader had open over the page (the drawer, the
 * display sheet, a sheet of the memorization; the reader clears a long press's sheet itself) closes first: it would
 * cover where the link leads.
 *
 * - «بحث» opens the search, over the memorization too, as its own button does.
 * - What «حفظي» asks for (today's portion, the weak spots, two ayahs side by side) enters memorization, ending a
 *   recitation or a scroll as the mode menu does: the memorization's controls take the place of theirs.
 * - A bookmark opens its page, showing its ayah as a search hit does, or the tafsir it marks.
 * - The ayah of the day opens its page, showing the ayah the same way. It ends the memorization, which would hide the
 *   words the reader has just read on the widget.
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
        link: AppLink,
        target: LinkTarget?,
        showFoundAyah: (page: Int, ayah: AyahKey) -> Unit,
    ) {
        panels.display = false
        drawerState.snapTo(DrawerValue.Closed)
        // Whatever leads elsewhere ends the portion under way: what is done of it is already recorded.
        if (panels.hifz.open && link !is SessionLink) panels.practicing = panels.hifz.end()
        when (link) {
            AppShortcut.SEARCH -> {
                closePracticeSheets()
                panels.searching = true
            }

            is SessionLink -> {
                panels.hifz.begin(link.item, panels.practicing)
                enterPractice(PracticeSheetRequest(tool = null))
            }

            WeakSpotsLink -> {
                enterPractice(PracticeSheetRequest(PracticeTool.REVIEW))
            }

            is CompareLink -> {
                target?.let { navigateToPage(it.page) }
                enterPractice(PracticeSheetRequest(tool = null, compare = link.ayah))
            }

            AppShortcut.BOOKMARK, is BookmarkLink, is AyahLink -> {
                if (link is AyahLink) panels.practicing = false
                if (target != null) openAyah(target, showFoundAyah)
            }

            AppShortcut.LISTEN, AppShortcut.DAILY -> {
                Unit
            }
        }
    }

    private fun enterPractice(request: PracticeSheetRequest) {
        panels.searching = false
        sessions.endAll()
        panels.practicing = true
        panels.sheetRequest = request
    }

    private fun openAyah(
        target: LinkTarget,
        showFoundAyah: (page: Int, ayah: AyahKey) -> Unit,
    ) {
        closePracticeSheets()
        panels.searching = false
        val source = target.source
        // As a search hit: the ayah shows first, then the page turns to it.
        if (source == null) showFoundAyah(target.page, target.key)
        navigateToPage(target.page)
        if (source != null) onOpenTafsir(target.key, source, null)
    }

    private fun closePracticeSheets() {
        if (panels.practicing) panels.sheetRequest = PracticeSheetRequest(tool = null)
    }
}
