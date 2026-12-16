package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.PackImageCache
import com.haithamassoli.aywabayan.ui.pack.PageOrnaments
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import com.haithamassoli.aywabayan.ui.study.TafsirReading
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.dsl.viewModel

/** The pages in the chosen mode. They collect what only they draw, so a new bookmark leaves the bars alone. */
@Composable
internal fun PagesInMode(
    position: ReaderPosition,
    mode: ReaderMode,
    practice: Memorization?,
    longPressed: PageSelection?,
    recited: PageSelection?,
    onOpenTafsirPicker: () -> Unit,
    // The reader's own: both are kept by the screen's entry.
    viewModel: ReaderViewModel = koinViewModel(),
) {
    val images = koinInject<PackImageCache>()
    val logger = koinInject<Logger>()
    val haptics = LocalHapticFeedback.current
    val tafsirMode = mode == ReaderMode.TAFSIR
    val foundAyah by viewModel.foundAyah.collectAsStateWithLifecycle()
    // The page highlights the long-pressed ayah while its sheet is open, else the ayah a search result opened,
    // else the one being recited.
    val selection = longPressed ?: foundAyah ?: recited
    val showSections by viewModel.topicSections.collectAsStateWithLifecycle()
    val bookmarkColors by viewModel.bookmarkColors.collectAsStateWithLifecycle()
    val savedMarks by viewModel.savedMarks.collectAsStateWithLifecycle()
    // Only the mushaf page draws these: the tafsir mode would decode about 12 MB of ornaments for nothing.
    val ornaments = rememberOrnaments(images, AyWaBayanThemeTokens.colors.isDark, enabled = !tafsirMode, logger)
    val numbersFont = if (tafsirMode) null else rememberPackFont(PackFont.QURAN_NUMBERS)
    if (tafsirMode) {
        TafsirReading(
            pagerState = position.pager,
            selectedAyah = selection?.hit?.ayah,
            foundAyah = foundAyah?.hit?.ayah,
            contentPadding = readerContentPadding(),
            onLongPressAyah = { page, ayah ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.select(PageSelection(page, PageHit.Ayah(ayah)))
            },
            onOpenPicker = onOpenTafsirPicker,
        )
    } else {
        MushafPager(
            position = position,
            pages = viewModel.pages,
            images = images,
            ornaments = ornaments,
            numbersFont = numbersFont,
            showSections = showSections,
            tajweed = mode == ReaderMode.TAJWEED,
            practice = practice,
            bookmarkColors = bookmarkColors,
            savedMarks = savedMarks,
            selection = selection,
            onTap = viewModel::toggleBars,
            onLongPress = { target ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.select(target)
            },
            logger = logger,
        )
    }
}

/**
 * Room above and below the tafsir list for the bars, which stay over it: the status bar and the top bar (none where
 * it stands in the [VerticalBar]), the bottom bar and the navigation bar, and a gap so the last card does not touch
 * the bar. At the sides, the page's room for a notch, a Dynamic Island or a sensor housing ([pageSides]).
 */
@Composable
private fun readerContentPadding(): PaddingValues {
    val density = LocalDensity.current
    val top = with(density) { WindowInsets.stableStatusBars.getTop(this).toDp() }
    val bottom = with(density) { WindowInsets.stableNavigationBars.getBottom(this).toDp() }
    val sides = pageSides
    val direction = LocalLayoutDirection.current
    return PaddingValues.Absolute(
        left = sides.calculateLeftPadding(direction),
        top = top + topBarHeight,
        right = sides.calculateRightPadding(direction),
        bottom = bottom + BarHeight + 16.dp,
    )
}

/**
 * The ornaments of the current theme; `null` until decoded (or when they cannot be). Nothing is decoded while not
 * [enabled]; ornaments decoded before stay, so the mushaf page has them at once when it comes back, unless the
 * theme changed meanwhile: they are kept with the theme they were decoded for, and those of the other theme are
 * never returned (the page draws without ornaments until the new set is decoded, not with the wrong colours).
 */
@Composable
private fun rememberOrnaments(
    images: PackImageCache,
    night: Boolean,
    enabled: Boolean,
    logger: Logger,
): PageOrnaments? {
    val decoded by produceState<Pair<Boolean, PageOrnaments?>?>(null, images, night, enabled) {
        if (!enabled) return@produceState
        val loaded =
            attemptOrNull({ images.ornaments(night) }) { e ->
                logger.e(e) { "Could not decode the page ornaments" }
            }
        value = night to loaded
    }
    return decoded?.takeIf { (decodedNight, _) -> decodedNight == night }?.second
}
