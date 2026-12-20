package com.haithamassoli.aywabayan.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.bookmarks.Bookmark
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkRepository
import com.haithamassoli.aywabayan.ui.bookmarks.fullName
import com.haithamassoli.aywabayan.ui.bookmarks.lastPlaced
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.shortcut_bookmark_long
import com.haithamassoli.aywabayan.ui.resources.shortcut_daily
import com.haithamassoli.aywabayan.ui.resources.shortcut_daily_long
import com.haithamassoli.aywabayan.ui.resources.shortcut_listen
import com.haithamassoli.aywabayan.ui.resources.shortcut_listen_long
import com.haithamassoli.aywabayan.ui.resources.shortcut_search
import com.haithamassoli.aywabayan.ui.resources.shortcut_search_long
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject

/**
 * The shortcuts of a long press on the app's icon (Android's app shortcuts, iOS's Home Screen quick actions), in the
 * order the platforms list them. The app already opens on the last page read, so none of them only reopens it: each
 * skips the taps to something a reader does again and again.
 *
 * [id] is what the platform stores and hands back: keep it when renaming the entry, since a shortcut pinned to an
 * Android home screen keeps it across updates.
 */
enum class AppShortcut(
    val id: String,
) {
    /** The search over the page, which also finds a surah, a juz or a page by its number. */
    SEARCH("search"),

    /** «ورد اليوم» of the memorization tools: today's new pages and reviews, or the plan's setup on the first day. */
    DAILY("daily"),

    /** The listening screen, resuming the recitation where it stopped. */
    LISTEN("listen"),

    /**
     * The bookmark placed last, on its ayah or on the tafsir it marks. Resolved when it opens, so the shortcut always
     * leads where the bookmark is now, even when the label is older than the last move.
     */
    BOOKMARK("bookmark"),
    ;

    companion object {
        fun of(id: String): AppShortcut? = entries.firstOrNull { it.id == id }
    }
}

/** One shortcut as the platform shows it: [title] (Android's short label), [longTitle], and iOS's [subtitle]. */
class AppShortcutItem(
    val shortcut: AppShortcut,
    val title: String,
    val longTitle: String,
    val subtitle: String?,
)

/**
 * The shortcut the reader chose, from the platform's launch until the screen it opens takes it: the navigation for
 * [AppShortcut.LISTEN], the reader for the others. Kept until then, so a cold launch that first shows the pack's
 * installation or the tour still opens it after them.
 */
object AppShortcuts {
    private val requested = MutableStateFlow<AppShortcut?>(null)
    internal val request: StateFlow<AppShortcut?> = requested.asStateFlow()

    /** Opens the shortcut with this [AppShortcut.id]; returns false for one this version does not know. */
    fun open(id: String): Boolean {
        val shortcut = AppShortcut.of(id) ?: return false
        requested.value = shortcut
        return true
    }

    /** The [AppShortcut.id] of the shortcut not opened yet, for the platform to keep across the end of its process. */
    val pending: String? get() = requested.value?.id

    /** Called once [shortcut] has been opened; a newer request made meanwhile stays. */
    internal fun consume(shortcut: AppShortcut) {
        requested.compareAndSet(shortcut, null)
    }
}

/**
 * Runs [close] whenever a shortcut is chosen. For a sheet kept in a screen's own saved state, which outlives the trip
 * to the home screen: it would cover where the shortcut leads.
 */
@Composable
internal fun ClosedByAppShortcut(close: () -> Unit) {
    val current by rememberUpdatedState(close)
    LaunchedEffect(Unit) { AppShortcuts.request.filterNotNull().collect { current() } }
}

/**
 * Hands the platform's shortcut list to the app, which shows it at the next long press on the icon. False when the
 * platform refused it, as Android does when an app updates its shortcuts too often from the background.
 */
internal expect fun publishAppShortcuts(items: List<AppShortcutItem>): Boolean

/**
 * Keeps the shortcuts in step with the bookmarks, while the app is on screen: Android limits how often an app in
 * the background may update them, and every change of a bookmark happens in the foreground anyway. Each return to
 * the app publishes the list again, which also retries a list the platform refused.
 */
@Composable
internal fun AppShortcutsEffect() {
    val bookmarks = koinInject<BookmarkRepository>()
    val logger = koinInject<Logger>()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(bookmarks, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            bookmarks.bookmarks
                .map { list -> list.lastPlaced() }
                .catch { e ->
                    // Without the bookmarks the three fixed shortcuts still go up.
                    logger.w(e) { "Could not read the bookmarks for the app shortcuts" }
                    emit(null)
                }.distinctUntilChanged()
                .collect { last ->
                    val published =
                        attemptOrNull({ publishAppShortcuts(shortcutItems(last)) }) { e ->
                            logger.w(e) { "Could not publish the app shortcuts" }
                        }
                    if (published == false) logger.w { "The platform refused the app shortcuts" }
                }
        }
    }
}

private suspend fun shortcutItems(last: Bookmark?): List<AppShortcutItem> =
    buildList {
        add(fixed(AppShortcut.SEARCH, Res.string.shortcut_search, Res.string.shortcut_search_long))
        add(fixed(AppShortcut.DAILY, Res.string.shortcut_daily, Res.string.shortcut_daily_long))
        add(fixed(AppShortcut.LISTEN, Res.string.shortcut_listen, Res.string.shortcut_listen_long))
        val placement = last?.placement
        if (last != null && placement != null) {
            val title = last.name ?: getString(last.color.fullName)
            val where = placement.key.arabicReference()
            add(
                AppShortcutItem(
                    AppShortcut.BOOKMARK,
                    title = title,
                    longTitle = getString(Res.string.shortcut_bookmark_long, title, where),
                    subtitle = where,
                ),
            )
        }
    }

private suspend fun fixed(
    shortcut: AppShortcut,
    title: StringResource,
    longTitle: StringResource,
) = AppShortcutItem(shortcut, getString(title), getString(longTitle), subtitle = null)
