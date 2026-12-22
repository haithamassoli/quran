package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.data.pack.DataPackState
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.data.settings.PageMode
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Starts loading what the first mushaf page draws (its line masks, the ornaments of the theme and the numbers
 * font) as soon as the pack is ready, while the reader still reads its start page from the databases. The caches
 * share a load in progress, so the reader's own requests join these instead of starting again.
 */
internal class StartupPrewarm(
    private val images: PackImageCache,
    private val fonts: PackFontCache,
    private val settings: SettingsRepository,
    private val logger: Logger,
) {
    /** Loads the first page's images in the light theme, or in the dark one when [night]. Never throws. */
    suspend fun prewarm(night: Boolean) {
        val mode = logger.loadOrNull("the page mode") { settings.pageMode.first() } ?: return
        // The tafsir mode and the text mushaf draw none of these, only ayahs in the Hafs font.
        if (mode == PageMode.TAFSIR || mode == PageMode.TEXT) {
            logger.loadOrNull("the Hafs font") { fonts.family(PackFont.HAFS) }
            return
        }
        // The reader opens on the last read page, as no route opens another page at start (ReaderViewModel).
        val page = logger.loadOrNull("the last page") { settings.lastPage.first() }?.takeIf(Mushaf::isValidPage) ?: 1
        coroutineScope {
            launch { logger.loadOrNull("the line images of page $page") { images.lineMasks(page) } }
            launch { logger.loadOrNull("the page ornaments") { images.ornaments(night) } }
            launch { logger.loadOrNull("the numbers font") { fonts.family(PackFont.QURAN_NUMBERS) } }
        }
    }
}

/**
 * Runs [StartupPrewarm] with the theme in use. Call it inside the app theme, once the stored theme is known: a
 * guess would decode the other theme's ornaments for nothing.
 *
 * @param opensOnReader whether the app opens on the reader; `null` until known. On another screen (the listening one,
 *   reopened) the page may never be looked at, and holds some 17 MB once decoded. The reader loads it when it shows.
 */
@Composable
internal fun StartupPrewarmEffect(
    packState: DataPackState,
    opensOnReader: Boolean?,
) {
    val prewarm = koinInject<StartupPrewarm>()
    val night by rememberUpdatedState(AyWaBayanThemeTokens.colors.isDark)
    // Not while the pack is checked: a first launch then goes on to copy the databases, and decodes already started
    // would carry on in the cache's scope beside the copy. Later launches measured no gain from the earlier start.
    val ready = packState == DataPackState.Ready && opensOnReader == true
    LaunchedEffect(prewarm, ready) { if (ready) prewarm.prewarm(night) }
}
