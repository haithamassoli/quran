package com.haithamassoli.aywabayan.ui.navigation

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
import com.haithamassoli.aywabayan.core.links.QuranLink
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.khatmaPage
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.data.bookmarks.Bookmark
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkRepository
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import com.haithamassoli.aywabayan.data.wird.WirdRepository
import com.haithamassoli.aywabayan.ui.bookmarks.fullName
import com.haithamassoli.aywabayan.ui.bookmarks.lastPlaced
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.awaitFullyDrawn
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.hifz.localDays
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.shortcut_bookmark_long
import com.haithamassoli.aywabayan.ui.resources.shortcut_daily
import com.haithamassoli.aywabayan.ui.resources.shortcut_daily_long
import com.haithamassoli.aywabayan.ui.resources.shortcut_khatma
import com.haithamassoli.aywabayan.ui.resources.shortcut_khatma_long
import com.haithamassoli.aywabayan.ui.resources.shortcut_listen
import com.haithamassoli.aywabayan.ui.resources.shortcut_listen_long
import com.haithamassoli.aywabayan.ui.resources.shortcut_search
import com.haithamassoli.aywabayan.ui.resources.shortcut_search_long
import com.haithamassoli.aywabayan.ui.resources.shortcut_wird
import com.haithamassoli.aywabayan.ui.resources.shortcut_wird_long
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject

/**
 * A place in the app that something outside it leads to: a shortcut of the app's icon, a row of a home-screen widget,
 * or an address of the site. [id] is what the platform stores and hands back to [AppShortcuts.open].
 */
sealed interface AppLink {
    val id: String

    companion object {
        /** The link [id] names, or `null` for one this version does not know, such as an ayah that does not exist. */
        fun of(id: String): AppLink? {
            val value = id.substringAfter(':')
            return when {
                id.startsWith("https:") || id.startsWith("http:") -> QuranLink.parse(id)?.let(::WebLink)
                id.startsWith("$BOOKMARK_LINK:") -> value.toLongOrNull()?.let(::BookmarkLink)
                id.startsWith("$AYAH_LINK:") -> AyahKey.parse(value)?.let(::AyahLink)
                id.startsWith("$COMPARE_LINK:") -> AyahKey.parse(value)?.let(::CompareLink)
                id == SESSION_LINK -> SessionLink()
                id.startsWith("$SESSION_LINK:") -> SessionLink(value)
                id == WeakSpotsLink.id -> WeakSpotsLink
                id.startsWith("$WIRD_READ_LINK:") -> WirdReadLink.of(value)
                id.startsWith(WIRD_GO_LINK) -> WirdGoLink(value)
                id == WirdAddLink.id -> WirdAddLink
                else -> AppShortcut.of(id)
            }
        }
    }
}

/**
 * An address of the site that Android's App Links or iOS's Universal Links hand to the app instead of the browser. It
 * only shows its place: it never starts the sound or the microphone, and saves none of the reader's choices.
 */
data class WebLink(
    val link: QuranLink,
) : AppLink {
    override val id: String get() = link.url

    /** It opens the listening screen, which the navigation does; the reader takes every other. */
    val listens: Boolean get() = link.mode == LinkMode.LISTENING
}

/** One bookmark of the widget «الفواصل», by its id: found when it opens, as [AppShortcut.BOOKMARK] is. */
data class BookmarkLink(
    val bookmark: Long,
) : AppLink {
    override val id: String get() = "$BOOKMARK_LINK:$bookmark"
}

/** The ayah of the widget «آية اليوم», shown on its page as a search hit is. */
data class AyahLink(
    val ayah: AyahKey,
) : AppLink {
    override val id: String get() = "$AYAH_LINK:$ayah"
}

/**
 * Today's portion of «حفظي», recited over the mushaf, from the [item] chosen on the hub or from the first one left. It,
 * [CompareLink] and [WeakSpotsLink] are links so that a session asked for just before the system ends the process still
 * opens.
 */
data class SessionLink(
    val item: String? = null,
) : AppLink {
    override val id: String get() = if (item == null) SESSION_LINK else "$SESSION_LINK:$item"
}

/** An ayah beside those that resemble it, in the memorization's own sheet. */
data class CompareLink(
    val ayah: AyahKey,
) : AppLink {
    override val id: String get() = "$COMPARE_LINK:$ayah"
}

/** The review of the weak spots, another sheet of the memorization. */
data object WeakSpotsLink : AppLink {
    override val id: String get() = "weak"
}

/**
 * «تابع القراءة» of «وردي»: the mushaf, on the [page] a khatma goes on from or where the reader is, or the tafsir beside
 * it, for the time there counts for another wird.
 */
data class WirdReadLink(
    val page: Int? = null,
    val tafsir: Boolean = false,
) : AppLink {
    override val id: String get() = "$WIRD_READ_LINK:" + if (tafsir) READ_TAFSIR else page?.toString().orEmpty()

    companion object {
        fun of(value: String) =
            WirdReadLink(value.toIntOrNull()?.takeIf { it in 1..Mushaf.PAGE_COUNT }, tafsir = value == READ_TAFSIR)
    }
}

/**
 * One [wird] of a row of the widget «وردي», by its `WirdCardRow.id`. Where it goes on from is found when it opens: the
 * row is older than what was read since.
 */
data class WirdGoLink(
    val wird: String,
) : AppLink {
    override val id: String get() = WIRD_GO_LINK + wird
}

/** «أضف وردًا», the ready wirds. */
data object WirdAddLink : AppLink {
    override val id: String get() = "wird-add"
}

/** What the platforms put before the id of a wird for its [WirdGoLink]. */
const val WIRD_GO_LINK = "wird-go:"
private const val WIRD_READ_LINK = "wird-read"
private const val READ_TAFSIR = "tafsir"
private const val BOOKMARK_LINK = "bookmark"
private const val AYAH_LINK = "ayah"
private const val SESSION_LINK = "session"
private const val COMPARE_LINK = "compare"

/**
 * The shortcuts of a long press on the app's icon (Android's app shortcuts, iOS's Home Screen quick actions), of which
 * [shortcutsFor] lists four. The app already opens on the last page read, so none of them only reopens it: each skips
 * the taps to something a reader does again and again. Siri, Spotlight and the Action button of an iPhone lead to some of
 * them too (`ReadingIntents.swift`).
 *
 * [id] is what the platform stores and hands back: keep it when renaming the entry, since a shortcut pinned to an
 * Android home screen keeps it across updates.
 */
enum class AppShortcut(
    override val id: String,
) : AppLink {
    /** The search over the page, which also finds a surah, a juz or a page by its number. */
    SEARCH("search"),

    /** «وردي», which the notification and the widget of the wird open too. */
    WIRD("wird"),

    /**
     * The mushaf, on the page the khatma goes on from: often not the last page read. Worked out when it opens, as the
     * page in the label is older than what was read by hand or counted by the widget since.
     */
    KHATMA("khatma"),

    /** «حفظي»: today's portion, or the first question of the plan before there is one. */
    DAILY("daily"),

    /** The listening screen, resuming the recitation where it stopped. */
    LISTEN("listen"),

    /**
     * The bookmark placed last, on its ayah or on the tafsir it marks. Resolved when it opens, so the shortcut always
     * leads where the bookmark is now, even when the label is older than the last move.
     */
    BOOKMARK(BOOKMARK_LINK),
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
 * The link the reader chose (an icon shortcut, a widget or an address of the site), from the platform's launch until the
 * screen it opens takes it: the navigation for [AppShortcut.LISTEN], the hubs, [AppShortcut.KHATMA] and a [WebLink]
 * that [listens][WebLink.listens], the reader for the others. Kept until then, so a cold launch that first shows the
 * pack's installation or the tour still opens it after them.
 */
object AppShortcuts {
    private val requested = MutableStateFlow<AppLink?>(null)
    internal val request: StateFlow<AppLink?> = requested.asStateFlow()

    /** Opens the link with this [AppLink.id]; returns false for one this version does not know. */
    fun open(id: String): Boolean {
        val link = AppLink.of(id) ?: return false
        requested.value = link
        return true
    }

    /** The [AppLink.id] of the link not opened yet, for the platform to keep across the end of its process. */
    val pending: String? get() = requested.value?.id

    /** [link] turned out to lead [to] another one, which opens in its place; a newer request made meanwhile stays. */
    internal fun lead(
        link: AppLink,
        to: AppLink,
    ) {
        requested.compareAndSet(link, to)
    }

    /** Called once [link] has been opened; a newer request made meanwhile stays. */
    internal fun consume(link: AppLink) {
        requested.compareAndSet(link, null)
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
internal expect suspend fun publishAppShortcuts(items: List<AppShortcutItem>): Boolean

/** What the shortcuts are chosen by, and the names of two of them. */
private data class ShortcutFacts(
    val khatmaPage: Int?,
    val hifz: Boolean,
    val bookmark: Bookmark?,
)

/**
 * The four shortcuts of a reader, as many as an iPhone lists. They change when a khatma, a plan of memorization or the
 * first bookmark begins or ends, and not from day to day: a reader finds a shortcut by its place. That is also why none
 * of them says what is left of today, which nobody would correct before the app is next opened.
 */
internal fun shortcutsFor(
    khatma: Boolean,
    hifz: Boolean,
    bookmark: Boolean,
): List<AppShortcut> =
    listOf(
        AppShortcut.SEARCH,
        if (khatma) AppShortcut.KHATMA else AppShortcut.WIRD,
        if (hifz) AppShortcut.DAILY else AppShortcut.LISTEN,
        when {
            bookmark -> AppShortcut.BOOKMARK
            hifz -> AppShortcut.LISTEN
            else -> AppShortcut.DAILY
        },
    )

/**
 * Keeps the shortcuts in step with the bookmarks, the khatma and the memorization, while the app is on screen: Android
 * limits how often an app in the background may update them, and nearly every change happens in the foreground anyway.
 * Each return to the app publishes the list again, which also retries a list the platform refused.
 *
 * Until the app is stopped and not only paused: the last pages read are written down as it pauses (`WirdCounter`), and
 * the page of the khatma would stay behind them.
 *
 * At a start they wait for the first page: nobody presses the icon of the app they are opening.
 */
@Composable
internal fun AppShortcutsEffect() {
    val bookmarks = koinInject<BookmarkRepository>()
    val wird = koinInject<WirdRepository>()
    val hifz = koinInject<HifzRepository>()
    val logger = koinInject<Logger>()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(bookmarks, wird, hifz, lifecycle) {
        // What cannot be read counts as not there: the other shortcuts still go up.
        fun <T> Flow<T>.orNone(what: String): Flow<T?> =
            map<T, T?> { it }.catch { e ->
                logger.w(e) { "Could not read $what for the app shortcuts" }
                emit(null)
            }
        val facts =
            combine(
                combine(wird.record, localDays()) { record, day -> record.khatmaPage(record.today(day)) }
                    .orNone("the wird"),
                hifz.record.map { it.started }.orNone("the memorization"),
                bookmarks.bookmarks.map { it.lastPlaced() }.orNone("the bookmarks"),
            ) { page, started, last -> ShortcutFacts(page, started == true, last) }
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            awaitFullyDrawn()
            facts.distinctUntilChanged().collect {
                val published =
                    attemptOrNull({ publishAppShortcuts(shortcutItems(it)) }) { e ->
                        logger.w(e) { "Could not publish the app shortcuts" }
                    }
                if (published == false) logger.w { "The platform refused the app shortcuts" }
            }
        }
    }
}

private suspend fun shortcutItems(facts: ShortcutFacts): List<AppShortcutItem> =
    shortcutsFor(facts.khatmaPage != null, facts.hifz, facts.bookmark?.placement != null).mapNotNull { shortcut ->
        when (shortcut) {
            AppShortcut.SEARCH -> fixed(shortcut, Res.string.shortcut_search, Res.string.shortcut_search_long)
            AppShortcut.WIRD -> fixed(shortcut, Res.string.shortcut_wird, Res.string.shortcut_wird_long)
            AppShortcut.KHATMA -> facts.khatmaPage?.let { khatma(it) }
            AppShortcut.DAILY -> fixed(shortcut, Res.string.shortcut_daily, Res.string.shortcut_daily_long)
            AppShortcut.LISTEN -> fixed(shortcut, Res.string.shortcut_listen, Res.string.shortcut_listen_long)
            AppShortcut.BOOKMARK -> facts.bookmark?.let { bookmark(it) }
        }
    }

private suspend fun khatma(page: Int): AppShortcutItem {
    val number = page.toArabicIndicDigits()
    return AppShortcutItem(
        AppShortcut.KHATMA,
        title = getString(Res.string.shortcut_khatma),
        longTitle = getString(Res.string.shortcut_khatma_long, number),
        subtitle = getString(Res.string.reader_page_number, number),
    )
}

private suspend fun bookmark(last: Bookmark): AppShortcutItem? {
    val where = last.placement?.key?.arabicReference() ?: return null
    val title = last.name ?: getString(last.color.fullName)
    return AppShortcutItem(
        AppShortcut.BOOKMARK,
        title = title,
        longTitle = getString(Res.string.shortcut_bookmark_long, title, where),
        subtitle = where,
    )
}

private suspend fun fixed(
    shortcut: AppShortcut,
    title: StringResource,
    longTitle: StringResource,
) = AppShortcutItem(shortcut, getString(title), getString(longTitle), subtitle = null)
