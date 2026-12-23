package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.OrnamentTheme
import com.haithamassoli.aywabayan.ui.pack.PackImageCache
import com.haithamassoli.aywabayan.ui.pack.PageOrnaments
import com.haithamassoli.aywabayan.ui.pack.ornamentTheme
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.dsl.viewModel

/**
 * The pages in the chosen mode. They collect what only they draw, so a new bookmark leaves the bars alone.
 *
 * @param followed the word the reader is reciting ([VoiceFollow]): on the mushaf page, and in the text mushaf.
 * @param moving the automatic scroll or the voice moves the page: the text mushaf's pinch tip waits, as the study tip
 *   does, rather than cover the lines being read.
 * @param onTap a tap on the mushaf page that is not for a word or a number: it shows or hides the bars.
 */
@Composable
internal fun PagesInMode(
    position: ReaderPosition,
    mode: ReaderMode,
    practice: Memorization?,
    longPressed: PageSelection?,
    recited: PageSelection?,
    followed: WordRef?,
    moving: Boolean,
    onTap: () -> Unit,
    onOpenTafsirPicker: () -> Unit,
    // The reader's own: both are kept by the screen's entry.
    viewModel: ReaderViewModel = koinViewModel(),
) {
    val images = koinInject<PackImageCache>()
    val logger = koinInject<Logger>()
    val haptics = LocalHapticFeedback.current
    val textPages = mode.textPages
    val foundAyah by viewModel.foundAyah.collectAsStateWithLifecycle()
    // The page highlights the long-pressed ayah while its sheet is open, else the ayah a search result opened,
    // else the one being recited.
    val selection = longPressed ?: foundAyah ?: recited
    val showSections by viewModel.topicSections.collectAsStateWithLifecycle()
    val bookmarkColors by viewModel.bookmarkColors.collectAsStateWithLifecycle()
    val savedMarks by viewModel.savedMarks.collectAsStateWithLifecycle()
    // Where the window is wide enough, the tafsir mode shows the page beside its tafsir, and the text mushaf beside
    // its text.
    val besidePage = if (textPages) tafsirBesidePage() else null
    val pageShown = !textPages || besidePage != null
    // Only the mushaf page draws these: the tafsir alone would decode about 12 MB of ornaments for nothing.
    val ornaments = rememberOrnaments(images, AyWaBayanThemeTokens.colors.ornamentTheme, enabled = pageShown, logger)
    val numbersFont = if (pageShown) rememberPackFont(PackFont.QURAN_NUMBERS) else null
    val longPress = viewModel.selectWithBuzz(haptics, fromPage = false)
    val pageLongPress = viewModel.selectWithBuzz(haptics, fromPage = true)
    // A tap on an ayah number opens the same actions as a long press on it, without the long press's buzz: a tap
    // gives none anywhere else in the reader.
    val tapMarker: (PageSelection) -> Unit = { viewModel.select(it, fromPage = true) }
    val inPane = textPages || (practice != null && practiceLayout(LocalWindowShape.current) is PracticeLayout.Panes)
    val mushaf: @Composable (Modifier, (PageSelection) -> Unit) -> Unit = { modifier, onLongPress ->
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
            onTap = onTap,
            onLongPress = onLongPress,
            logger = logger,
            modifier = modifier,
            // Beside the tafsir or the memorization panel the page stands in a pane already clear of the window's edges.
            margin = if (inPane) 0.dp else cutoutSide,
            // Only on the page alone, in the reading and tajweed modes: beside the tafsir or the text mushaf a tap on
            // the page stays a tap on the page, and the memorization has its own taps ([Memorization]).
            onTapMarker = tapMarker.takeIf { !textPages && practice == null },
            followed = followed,
        )
    }
    if (textPages) {
        TafsirMode(
            position = position,
            quranText = mode == ReaderMode.TEXT,
            beside = besidePage,
            selectedAyah = selection?.hit?.ayah,
            foundAyah = foundAyah?.hit?.ayah,
            onLongPressAyah = { page, ayah -> longPress(PageSelection(page, PageHit.Ayah(ayah))) },
            onLongPressPage = pageLongPress,
            onOpenPicker = onOpenTafsirPicker,
            followed = followed.takeIf { mode == ReaderMode.TEXT },
            tipWaits = moving,
            page = mushaf,
        )
    } else {
        mushaf(Modifier, pageLongPress)
    }
}

/** A long press: it buzzes, then selects its target ([ReaderViewModel.select]). */
private fun ReaderViewModel.selectWithBuzz(
    haptics: HapticFeedback,
    fromPage: Boolean,
): (PageSelection) -> Unit =
    { target ->
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        select(target, fromPage)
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
    theme: OrnamentTheme,
    enabled: Boolean,
    logger: Logger,
): PageOrnaments? {
    val decoded by produceState<Pair<OrnamentTheme, PageOrnaments?>?>(null, images, theme, enabled) {
        if (!enabled) return@produceState
        val loaded =
            attemptOrNull({ images.ornaments(theme) }) { e ->
                logger.e(e) { "Could not decode the page ornaments" }
            }
        value = theme to loaded
    }
    return decoded?.takeIf { (decodedTheme, _) -> decodedTheme == theme }?.second
}
