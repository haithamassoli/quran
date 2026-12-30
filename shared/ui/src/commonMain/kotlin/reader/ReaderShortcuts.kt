package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.links.LinkMode
import com.haithamassoli.aywabayan.core.links.LinkPlace
import com.haithamassoli.aywabayan.core.links.QuranLink
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.bookmarks.Bookmark
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkRepository
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.data.settings.PageMode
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
import com.haithamassoli.aywabayan.ui.navigation.WebLink
import com.haithamassoli.aywabayan.ui.navigation.WirdAddLink
import com.haithamassoli.aywabayan.ui.navigation.WirdGoLink
import com.haithamassoli.aywabayan.ui.navigation.WirdReadLink
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.filterNotNull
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

/** Where a link leads in the mushaf: the [page], and the ayah [key] on it, its tafsir [source] or its [word]. */
internal class LinkTarget(
    val page: Int,
    val key: AyahKey,
    val source: String? = null,
    val word: WordRef? = null,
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
            is WebLink -> webTarget(link.link)
            is AppShortcut, is SessionLink, WeakSpotsLink, is WirdReadLink, is WirdGoLink, WirdAddLink -> null
        }

    /** The page is known without the pack; the word only counts when the ayah has as many. */
    private suspend fun webTarget(link: QuranLink): LinkTarget {
        val page = link.place.page
        val word =
            link.word?.let { WordRef(link.place.start, it) }?.takeIf { asked ->
                val printed = logger.loadOrNull("the words of page $page") { mushaf.page(page) }
                printed?.lines.orEmpty().any { line -> line.words.any { it.word == asked } }
            }
        // Of a page or a whole surah it would be the tafsir of an ayah the link does not name.
        return LinkTarget(page, link.place.start, link.tafsir.takeIf { link.place is LinkPlace.Ayahs }, word)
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
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val targets = koinInject<LinkTargets>()
    val currentOpen by rememberUpdatedState(open)
    // The requests themselves and not a state of them, as in the navigation's own effect (`AppShortcutEffect`).
    LaunchedEffect(targets, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            AppShortcuts.request.filterNotNull().filterNot { it.isNavigations }.collectLatest { chosen ->
                currentOpen(chosen, targets.find(chosen))
                AppShortcuts.consume(chosen)
            }
        }
    }
}

/** The navigation opens it, over the reader or in its place (`AppShortcutEffect`). */
private val AppLink.isNavigations: Boolean
    get() =
        when (this) {
            AppShortcut.LISTEN, AppShortcut.DAILY, AppShortcut.WIRD, AppShortcut.KHATMA -> true
            is WirdGoLink, WirdAddLink -> true
            is WebLink -> listens
            else -> false
        }

/**
 * Opens an icon shortcut, a widget's link or an address of the site on the reader. What the reader had open over the
 * page (the drawer, the display sheet, a sheet of the memorization; the reader clears a long press's sheet itself)
 * closes first: it would cover where the link leads.
 *
 * - «بحث» opens the search, over the memorization too, as its own button does.
 * - What «حفظي» asks for (today's portion, the weak spots, two ayahs side by side) enters memorization, ending a
 *   recitation or a scroll as the mode menu does: the memorization's controls take the place of theirs.
 * - A bookmark opens its page, showing its ayah as a search hit does, or the tafsir it marks.
 * - The ayah of the day opens its page, showing the ayah the same way. It ends the memorization, which would hide the
 *   words the reader has just read on the widget.
 * - «تابع القراءة» of «وردي» shows the mushaf, or the tafsir, whichever its time counts in.
 * - An address of the site opens its page in the mode it names, for this visit, or in the reader's own. Its ayahs show
 *   the same way; a word opens its study, and a tafsir its screen, which offers to download a book that is not here.
 *   It ends the memorization too, unless that is the mode it names.
 */
internal class ReaderShortcutTarget(
    private val panels: ReaderPanels,
    private val drawerState: DrawerState,
    private val sessions: ReaderSessions,
    private val navigateToPage: (Int) -> Unit,
    private val onOpenTafsir: (AyahKey, String?, String?) -> Unit,
) {
    suspend fun open(
        link: AppLink,
        target: LinkTarget?,
        viewModel: ReaderViewModel,
    ) {
        clearPage(link)
        // It leads elsewhere: «استمع وردّد» would hold the page, and keep it out of the reading history.
        viewModel.practiceSessions.listen.leave()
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
                if (target != null) viewModel.openAyah(target)
            }

            is WebLink -> {
                if (target != null) viewModel.openWebLink(link.link, target)
            }

            is WirdReadLink -> {
                viewModel.readWird(link)
            }

            AppShortcut.LISTEN, AppShortcut.DAILY, AppShortcut.WIRD, AppShortcut.KHATMA -> {}

            is WirdGoLink, WirdAddLink -> {}
        }
    }

    /** In a view whose time counts for the wird: the tafsir's own, or the reader's view of the mushaf. */
    private fun ReaderViewModel.readWird(link: WirdReadLink) {
        panels.practicing = false
        panels.searching = false
        lendPageMode(null)
        val studying = pageMode.value == PageMode.TAFSIR
        if (studying != link.tafsir) lendPageMode(if (link.tafsir) PageMode.TAFSIR else PageMode.READING)
        link.page?.let(navigateToPage)
    }

    private suspend fun clearPage(link: AppLink) {
        panels.display = false
        panels.tajweedKey = false
        panels.similar = null
        panels.surah = null
        drawerState.snapTo(DrawerValue.Closed)
        // Whatever leads elsewhere ends the portion under way: what is done of it is already recorded.
        if (panels.hifz.open && link !is SessionLink) panels.practicing = panels.hifz.end()
    }

    private fun enterPractice(request: PracticeSheetRequest) {
        panels.searching = false
        sessions.endAll()
        panels.practicing = true
        panels.sheetRequest = request
    }

    private fun ReaderViewModel.openWebLink(
        link: QuranLink,
        target: LinkTarget,
    ) {
        if (link.mode == LinkMode.PRACTICE) {
            if (!panels.practicing) openPractice.session.lend()
            // The mode of an earlier link does not wait behind the memorization.
            lendPageMode(null)
            navigateToPage(target.page)
            enterPractice(PracticeSheetRequest(tool = null))
            return
        }
        panels.practicing = false
        // As the mode menu does: a scroll or the reader's voice belongs to the view it started in.
        sessions.yieldToRecitation()
        lendPageMode(link.mode?.readerMode?.saved)
        val place = link.place
        val word = target.word
        when {
            word != null -> {
                panels.searching = false
                navigateToPage(target.page)
                select(PageSelection(target.page, PageHit.Word(word)))
            }

            place is LinkPlace.Ayahs -> {
                openAyah(target, place.last)
            }

            else -> {
                panels.searching = false
                navigateToPage(target.page)
            }
        }
    }

    private fun ReaderViewModel.openAyah(
        target: LinkTarget,
        last: Int = target.key.ayah,
    ) {
        closePracticeSheets()
        panels.searching = false
        val source = target.source
        // As a search hit: the ayah shows first, then the page turns to it.
        if (source == null) showFoundAyah(target.page, target.key, last)
        navigateToPage(target.page)
        if (source != null) onOpenTafsir(target.key, source, null)
    }

    private fun closePracticeSheets() {
        if (panels.practicing) panels.sheetRequest = PracticeSheetRequest(tool = null)
    }
}
