package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.data.settings.TajweedFocus
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.OrnamentTheme
import com.haithamassoli.aywabayan.ui.pack.PackImageCache
import com.haithamassoli.aywabayan.ui.pack.PageOrnaments
import com.haithamassoli.aywabayan.ui.pack.ornamentTheme
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import com.haithamassoli.aywabayan.ui.reader.rendering.TintedAyahs
import com.haithamassoli.aywabayan.ui.similar.SimilarMarks
import com.haithamassoli.aywabayan.ui.similar.rememberSimilarMarks
import com.haithamassoli.aywabayan.ui.study.tafsir.AyahPresses
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * The pages in the chosen mode. They collect what only they draw, so a new bookmark leaves the bars alone.
 *
 * The pager keeps three pages composed, and composes each of them again when anything it is given is new. So the bars
 * and the word of the voice are only asked for where they matter ([barsVisible], [followed]), and the callbacks made
 * here are remembered.
 *
 * @param recited the recited ayah, asked here: nothing around the pages shows it.
 * @param repeated the ayahs the recitation repeats, tinted on the mushaf page.
 * @param followed the word the reader is reciting ([VoiceFollow.following]): on the mushaf page, which asks as it
 *   draws, and in the text mushaf, where the text of its ayah does.
 * @param moving the automatic scroll or the voice moves the page: the text mushaf's pinch tip waits, as the study tip
 *   does, rather than cover the lines being read.
 * @param barsVisible whether the top bar is shown, for the place of that tip. Asked there ([TafsirMode]): read here,
 *   each show or hide of the bars would compose the pages again.
 * @param onOpenSimilar a tap on a word underlined for its similar passages; `null` where none is underlined, whatever
 *   the setting says: while the reader recites or recalls.
 * @param onOpenSurah a press on a surah's name: its card opens. Not while memorizing.
 * @param onTap a tap on the mushaf page or the text mushaf that is not for a number: it shows or hides the bars.
 */
@Composable
internal fun PagesInMode(
    position: ReaderPosition,
    mode: ReaderMode,
    practice: Memorization?,
    longPressed: PageSelection?,
    recited: () -> PageSelection?,
    repeated: () -> ClosedRange<AyahKey>?,
    followed: (() -> WordRef?)?,
    moving: Boolean,
    barsVisible: () -> Boolean,
    onTap: () -> Unit,
    onOpenTafsirPicker: () -> Unit,
    onOpenSimilar: ((ComparisonRequest) -> Unit)?,
    onOpenSurah: (page: Int, surah: Int) -> Unit,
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
    val selection = longPressed ?: foundAyah ?: recited()
    val showSections by viewModel.topicSections.collectAsStateWithLifecycle()
    val similar = viewModel.similarIn(mode, onOpenSimilar)
    val bookmarkColors by viewModel.bookmarkColors.collectAsStateWithLifecycle()
    val savedMarks by viewModel.savedMarks.collectAsStateWithLifecycle()
    // Where the window is wide enough, the tafsir mode shows the page beside its tafsir, and the text mushaf beside
    // its text.
    val besidePage = if (textPages) tafsirBesidePage() else null
    val pageShown = !textPages || besidePage != null
    // Only the mushaf page draws these: the tafsir alone would decode about 7 MB of ornaments for nothing.
    val ornaments = rememberOrnaments(images, AyWaBayanThemeTokens.colors.ornamentTheme, enabled = pageShown, logger)
    val numbersFont = if (pageShown) rememberPackFont(PackFont.QURAN_NUMBERS) else null
    // The text mushaf answers to the same presses as the page: used there, they need no tip any more.
    val inText = mode == ReaderMode.TEXT
    val pageLongPress = remember(viewModel, haptics) { viewModel.selectWithBuzz(haptics, fromPage = true) }
    val mushaf: @Composable (Modifier, (PageSelection) -> Unit) -> Unit = { modifier, onLongPress ->
        MushafPager(
            position = position,
            pages = viewModel.pages,
            images = images,
            ornaments = ornaments,
            numbersFont = numbersFont,
            showSections = showSections,
            tajweed = viewModel.tajweedIn(mode),
            practice = practice,
            bookmarkColors = bookmarkColors,
            savedMarks = savedMarks,
            tinted = rememberTints(selection, repeated, foundAyah),
            onTap = onTap,
            onLongPress = onLongPress,
            logger = logger,
            modifier = modifier,
            margin = pageMargin(textPages, practice),
            // Only on the page alone, in the reading and tajweed modes: beside the tafsir or the text mushaf a tap on
            // the page stays a tap on the page, and the memorization has its own taps ([Memorization]).
            // It opens the same actions as a long press on the number, without the long press's buzz: a tap gives none
            // anywhere else in the reader.
            onTapMarker = if (textPages || practice != null) null else ({ viewModel.select(it, fromPage = true) }),
            followed = followed,
            similar = similar,
            surahs = rememberPageSurahs(onOpenSurah, practice, taps = position.namesTakeTaps),
        )
    }
    if (textPages) {
        TafsirMode(
            position = position,
            quranText = inText,
            beside = besidePage,
            selectedAyahs = selection?.hit?.span,
            foundAyah = foundAyah?.hit?.ayah,
            presses = rememberAyahPresses(viewModel, inText, onTap, similar, onOpenSurah, position.namesTakeTaps),
            onLongPressPage = pageLongPress,
            onOpenPicker = onOpenTafsirPicker,
            followed = followed.takeIf { inText },
            tipWaits = moving,
            barsVisible = barsVisible,
            page = mushaf,
        )
    } else {
        mushaf(Modifier, pageLongPress)
    }
}

/** What each page tints: the [selection], the ayahs [repeated], and the one [found] by a search or a link. */
@Composable
private fun rememberTints(
    selection: PageSelection?,
    repeated: () -> ClosedRange<AyahKey>?,
    found: PageSelection?,
): (page: Int) -> TintedAyahs {
    val opened = rememberOpenedAyah(found)
    return { page ->
        TintedAyahs(
            selection?.takeIf { it.page == page }?.hit?.span,
            repeated(),
            opened?.takeIf { it.page == page },
        )
    }
}

/** Beside the tafsir or the memorization panel the page stands in a pane already clear of the window's edges. */
@Composable
private fun pageMargin(
    textPages: Boolean,
    practice: Memorization?,
): Dp {
    val inPane = textPages || (practice != null && practiceLayout(LocalWindowShape.current) is PracticeLayout.Panes)
    return if (inPane) 0.dp else cutoutSide
}

/**
 * What a press on a surah's name does on the drawn page: nothing while memorizing, whose own presses reveal the words.
 *
 * @param taps whether a tap does it too ([ReaderPosition.namesTakeTaps]). Beside the text as well, where every other
 *   tap is for the bars.
 */
@Composable
private fun rememberPageSurahs(
    open: (page: Int, surah: Int) -> Unit,
    practice: Memorization?,
    taps: Boolean,
): SurahPresses? = rememberSurahPresses(open, taps, LocalHapticFeedback.current).takeIf { practice == null }

/** The rules the page colours: `null` outside the tajweed mushaf. */
@Composable
private fun ReaderViewModel.tajweedIn(mode: ReaderMode): TajweedFocus? =
    tajweedFocus.collectAsStateWithLifecycle().value.takeIf { mode == ReaderMode.TAJWEED }

/** The words underlined for their similar passages: none in the tafsir mode, nor where they would not [open]. */
@Composable
private fun ReaderViewModel.similarIn(
    mode: ReaderMode,
    open: ((ComparisonRequest) -> Unit)?,
): SimilarMarks? {
    val chosen by similarMarks.collectAsStateWithLifecycle()
    val everywhere by similarEverywhere.collectAsStateWithLifecycle()
    return rememberSimilarMarks(chosen && open != null && mode != ReaderMode.TAFSIR, everywhere) { page, word ->
        open?.invoke(ComparisonRequest(page, word.ayah, word))
    }
}

/** What a press on an ayah's text does ([AyahPresses]): in the tafsir mode, its actions on a long press alone. */
@Composable
private fun rememberAyahPresses(
    viewModel: ReaderViewModel,
    inText: Boolean,
    onTap: () -> Unit,
    similar: SimilarMarks?,
    onOpenSurah: (page: Int, surah: Int) -> Unit,
    surahTaps: Boolean,
): AyahPresses {
    val haptics = LocalHapticFeedback.current
    val surahs = rememberSurahPresses(onOpenSurah, surahTaps)
    return remember(viewModel, haptics, inText, onTap, similar, surahs) {
        val longPress = viewModel.selectWithBuzz(haptics, fromPage = inText)
        val study = { page: Int, word: WordRef -> longPress(PageSelection(page, PageHit.Word(word))) }
        AyahPresses(
            actions = { page, ayah, byTap ->
                val target = PageSelection(page, PageHit.Ayah(ayah))
                if (byTap) viewModel.select(target, fromPage = true) else longPress(target)
            },
            study = study.takeIf { inText },
            tap = onTap.takeIf { inText },
            similar = similar,
            surahs = surahs,
        )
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
 * The ornaments of the current theme, each `null` until it is decoded (or when it cannot be). Nothing is decoded while
 * not [enabled]; ornaments decoded before stay, so the mushaf page has them at once when it comes back, unless the
 * theme changed meanwhile: they are kept with the theme they were decoded for, and those of the other theme are
 * never returned (the page draws without an ornament until the new one is decoded, not with the wrong colours).
 */
@Composable
private fun rememberOrnaments(
    images: PackImageCache,
    theme: OrnamentTheme,
    enabled: Boolean,
    logger: Logger,
): PageOrnaments? {
    // From the first frame, where the start has asked for them already (StartupPrewarm). Those of another theme are let
    // go of, as PackImageCache does.
    val begun = remember(theme) { if (enabled) images.begunOrnaments(theme)?.let { theme to it } else null }
    val ornaments by produceState(begun, images, theme, enabled) {
        if (!enabled) return@produceState
        attemptOrNull({ images.ornaments(theme, onStart = { value = theme to it }) }) { e ->
            logger.e(e) { "Could not decode the page ornaments" }
        }
    }
    return ornaments?.takeIf { (ofTheme, _) -> ofTheme == theme }?.second
}
