package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.data.pack.DataPack
import com.haithamassoli.aywabayan.data.pack.DataPackState
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.data.settings.PageMode
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.isDark
import com.haithamassoli.aywabayan.ui.reader.ReaderPages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.mp.KoinPlatform

/**
 * Starts loading what the first mushaf page draws: its data, its line masks, the ornaments of the theme and the
 * numbers font. The caches of images and fonts share a load in progress, so the reader's own requests join these
 * instead of starting again.
 *
 * At an everyday start it begins before there is a screen ([begin]), so that the reader finds them in its first frame;
 * else once the screen knows that it leads to the reader ([StartupPrewarmEffect]).
 */
internal class StartupPrewarm(
    private val images: PackImageCache,
    private val fonts: PackFontCache,
    private val pages: ReaderPages,
    private val dataPack: DataPack,
    private val settings: SettingsRepository,
    private val logger: Logger,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    /**
     * Checks the pack, and when it is in place and the app opens on the reader, loads the first page. A start that has
     * to copy the pack first leaves the page to the screen: it is a matter of seconds, in which the theme may change.
     *
     * Reads the memorization options too, which the reader waits for before it shows its page. They are a longer text to
     * decode than the other settings, and no use to a process without a screen.
     *
     * @param systemDark the system is in its dark mode, which the reader may have chosen to follow.
     */
    fun begin(systemDark: Boolean): Job =
        scope.launch {
            launch { dataPack.ensureInstalled() }
            launch { logger.loadOrNull("the memorization options") { settings.memorization.first() } }
            if (dataPack.state.first { it != DataPackState.Checking } != DataPackState.Ready) return@launch
            val theme = logger.loadOrNull("the theme of the first page") { themeOfReader(systemDark) } ?: return@launch
            prewarm(theme)
        }

    /** The frames of the page the app opens on; `null` when it opens on the tour or on the listening screen. */
    private suspend fun themeOfReader(systemDark: Boolean): OrnamentTheme? =
        if (settings.tourCompleted.first() && !settings.listeningOpen.first()) {
            OrnamentTheme(settings.themeMode.first().isDark(systemDark), settings.ornamentStyle.first())
        } else {
            null
        }

    /** Loads the first page, with the ornaments of [theme]. Never throws. */
    suspend fun prewarm(theme: OrnamentTheme) {
        val mode = logger.loadOrNull("the page mode") { settings.pageMode.first() } ?: return
        // The tafsir mode and the text mushaf draw none of these, only ayahs in the Hafs font.
        if (mode == PageMode.TAFSIR || mode == PageMode.TEXT) {
            logger.loadOrNull("the Hafs font") { fonts.family(PackFont.HAFS) }
            return
        }
        // The reader opens on the last read page, as no route opens another page at start (ReaderViewModel).
        val page = logger.loadOrNull("the last page") { settings.lastPage.first() }?.takeIf(Mushaf::isValidPage) ?: 1
        coroutineScope {
            val loaded = async { pages.load(page) }
            launch { logger.loadOrNull("the line images of page $page") { images.lineMasks(page) } }
            // What the page draws comes first, and only its data tells what that is.
            launch { logger.loadOrNull("the page ornaments") { images.ornaments(theme, first = loaded.await()?.page) } }
            launch { logger.loadOrNull("the numbers font") { fonts.family(PackFont.QURAN_NUMBERS) } }
        }
    }
}

/**
 * Loads the reader's first page while the platform still prepares the window ([StartupPrewarm.begin]). Call it where the
 * app's screen is created, not where a process starts, which may be for a reminder or a widget alone.
 */
fun prewarmFirstPage(systemDark: Boolean) {
    KoinPlatform.getKoin().get<StartupPrewarm>().begin(systemDark)
}

/**
 * Runs [StartupPrewarm] with the theme in use. Call it inside the app theme, once the stored theme is known: a
 * guess would decode the other theme's ornaments for nothing.
 *
 * @param opensOnReader whether the app opens on the reader, or on the tour, which ends there; `null` until known. On
 *   another screen (the listening one, reopened) the page may never be looked at, and holds some 12 MB once decoded.
 *   The reader loads it when it shows.
 */
@Composable
internal fun StartupPrewarmEffect(
    packState: DataPackState,
    opensOnReader: Boolean?,
) {
    val prewarm = koinInject<StartupPrewarm>()
    val theme by rememberUpdatedState(AyWaBayanThemeTokens.colors.ornamentTheme)
    // Not while the pack is checked: a first launch then goes on to copy the databases, and decodes already started
    // would carry on in the cache's scope beside the copy.
    val ready = packState == DataPackState.Ready && opensOnReader == true
    LaunchedEffect(prewarm, ready) { if (ready) prewarm.prewarm(theme) }
}
