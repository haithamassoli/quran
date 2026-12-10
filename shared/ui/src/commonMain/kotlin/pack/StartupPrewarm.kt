package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.data.pack.DataPackState
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Starts loading what the first mushaf page draws (its line masks, the ornaments of the theme and the numbers
 * font) while the app still checks the pack and the reader reads its start page. These come straight from the
 * pack files, not from the databases the pack check installs, so they need not wait for it. The caches share
 * a load in progress, so the reader's own requests join these instead of starting again.
 */
internal class StartupPrewarm(
    private val images: PackImageCache,
    private val fonts: PackFontCache,
    private val settings: SettingsRepository,
    private val logger: Logger,
) {
    /** Loads the first page's images in the light theme, or in the dark one when [night]. Never throws. */
    suspend fun prewarm(night: Boolean) {
        // The tafsir mode draws none of these.
        val tafsirMode = logger.loadOrNull("the tafsir mode") { settings.tafsirMode.first() } ?: return
        if (tafsirMode) return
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
 */
@Composable
internal fun StartupPrewarmEffect(packState: DataPackState) {
    val prewarm = koinInject<StartupPrewarm>()
    val night by rememberUpdatedState(AyWaBayanThemeTokens.colors.isDark)
    // A first launch copies the databases while installing; the reader is seconds away then, so the disk is left
    // to the copy.
    val due = packState == DataPackState.Checking || packState == DataPackState.Ready
    LaunchedEffect(prewarm, due) { if (due) prewarm.prewarm(night) }
}
