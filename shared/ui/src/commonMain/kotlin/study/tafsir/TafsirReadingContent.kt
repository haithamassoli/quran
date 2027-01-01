package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.ui.annotations.AnnotatedStudyPart
import com.haithamassoli.aywabayan.ui.annotations.AnnotationSheets
import com.haithamassoli.aywabayan.ui.annotations.EntryKey
import com.haithamassoli.aywabayan.ui.annotations.TafsirAnnotator
import com.haithamassoli.aywabayan.ui.annotations.annotationToolbarRoom
import com.haithamassoli.aywabayan.ui.annotations.detectTapsOutside
import com.haithamassoli.aywabayan.ui.designsystem.KeepUnderPinch
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.ReportFullyDrawnWhen
import com.haithamassoli.aywabayan.ui.designsystem.TextZoom
import com.haithamassoli.aywabayan.ui.designsystem.components.CardSlice
import com.haithamassoli.aywabayan.ui.designsystem.pinchToZoomText
import com.haithamassoli.aywabayan.ui.designsystem.textBase
import com.haithamassoli.aywabayan.ui.designsystem.textZoomPreview
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import com.haithamassoli.aywabayan.ui.reader.rendering.AyahSpan
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_none_chosen
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_title
import com.haithamassoli.aywabayan.ui.study.StudyCardPart
import com.haithamassoli.aywabayan.ui.study.StudyTextStyles
import com.haithamassoli.aywabayan.ui.study.rememberStudyTextStyles
import org.jetbrains.compose.resources.stringResource

/**
 * The reader's tafsir mode and text mushaf, in the Ayah app's style: the same right-to-left pager over the 604
 * pages as the mushaf (it shares the reader's [PagerState], so switching modes keeps the page), each page a
 * scrolling list of its ayahs, every ayah followed by the chosen tafsirs in the reader's order, or alone in the text
 * mushaf. A long press on an ayah opens its actions sheet; the text mushaf answers to more ([AyahPresses]). Its
 * vertical layout is one list of all the pages ([TextColumnContent]). Two fingers size the text
 * ([pinchToZoomText]).
 *
 * @param choice the chosen tafsirs in the reader's order, or the Quran text alone; `null` until read.
 * @param loadPage reads a page with the texts of the given sources; `null` when it cannot be read.
 * @param zoom the size of the text, which a pinch changes.
 * @param onPinch once a pinch ends.
 * @param selectedAyahs the long-pressed ayah, or the ones a link points at, highlighted while its sheet is open.
 * @param foundAyah the ayah a search result opened; the page that holds it scrolls to it.
 * @param contentPadding room for the reader's bars, which stay over the list.
 * @param followed the word the reader is reciting, tinted where it is and kept in view on the page on screen; `null`
 *   where the voice is not followed. Asked by the texts of the ayahs ([FollowedWord]).
 * @param textPage told which page and which list are on screen, for the reader's automatic scroll.
 */
@Composable
internal fun TafsirReadingPager(
    state: PagerState,
    choice: TafsirModeChoice?,
    loadPage: suspend (number: Int, sources: List<TafsirSource>) -> TafsirPage?,
    zoom: TextZoom,
    selectedAyahs: AyahSpan?,
    foundAyah: AyahKey?,
    contentPadding: PaddingValues,
    presses: AyahPresses,
    onOpenPicker: () -> Unit,
    onPinch: () -> Unit,
    modifier: Modifier = Modifier,
    followed: (() -> WordRef?)? = null,
    textPage: CurrentTextPage? = null,
) {
    val ambientDirection = LocalLayoutDirection.current
    if (textPage != null) {
        DisposableEffect(textPage, state) {
            textPage.pager = state
            onDispose { if (textPage.pager === state) textPage.pager = null }
        }
    }
    val haptics = LocalHapticFeedback.current
    // The pinch's handler lives as long as [zoom]; it asks and calls whatever is current.
    val pinched by rememberUpdatedState(onPinch)
    val turned by rememberUpdatedState(state)
    // The page the reader opened on reports the end of startup; read without observing, so turning pages does not
    // recompose the pager.
    val firstPage = remember(state) { Snapshot.withoutReadObservation { state.currentPage } + 1 }
    // Read right to left like the mushaf pager, whatever the ambient direction; the pages get it back.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        HorizontalPager(
            state = state,
            modifier =
                modifier
                    .fillMaxSize()
                    .background(AyWaBayanThemeTokens.colors.quranBackground)
                    // Before the preview's layer, so that the fingers are measured on the page as laid out.
                    .pinchToZoomText(
                        zoom = zoom,
                        canStart = { !turned.isScrollInProgress },
                        onStep = { haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) },
                        onPinched = { pinched() },
                    ).textZoomPreview(zoom),
            beyondViewportPageCount = 1,
            key = { it },
        ) { index ->
            val number = index + 1
            // The page on screen keeps the line under the fingers in place; the neighbours keep their tops.
            val current by remember(state, index) { derivedStateOf { state.currentPage == index } }
            // The recited word is brought into view only on a page that stands still: the request reaches the pager
            // too, and in a turn it would take the pager over and end the turn halfway.
            val settled by remember(state, index) {
                derivedStateOf { state.settledPage == index && !state.isScrollInProgress }
            }
            CompositionLocalProvider(LocalLayoutDirection provides ambientDirection) {
                if (choice == null) {
                    TafsirsLoading()
                } else {
                    TafsirPageContent(
                        number = number,
                        choice = choice,
                        loadPage = loadPage,
                        zoom = zoom,
                        current = current,
                        selectedAyahs = selectedAyahs,
                        foundAyah = foundAyah,
                        contentPadding = contentPadding,
                        reportsFirstDraw = number == firstPage,
                        presses = presses,
                        onOpenPicker = onOpenPicker,
                        followed = followed,
                        revealFollowed = { settled },
                        textPage = textPage,
                    )
                }
            }
        }
    }
}

private sealed interface PageLoad {
    data object Loading : PageLoad

    data object Failed : PageLoad

    /**
     * [largeAyahs] goes with the rows, so the ayahs keep their size until the rows of a new choice replace them; the
     * [page] they were made from holds the texts' segments, which the reader annotates.
     */
    data class Loaded(
        val rows: List<TafsirRow>,
        val largeAyahs: Boolean,
        val page: TafsirPage,
    ) : PageLoad
}

@Composable
private fun TafsirPageContent(
    number: Int,
    choice: TafsirModeChoice,
    loadPage: suspend (number: Int, sources: List<TafsirSource>) -> TafsirPage?,
    zoom: TextZoom,
    current: Boolean,
    selectedAyahs: AyahSpan?,
    foundAyah: AyahKey?,
    contentPadding: PaddingValues,
    reportsFirstDraw: Boolean,
    presses: AyahPresses,
    onOpenPicker: () -> Unit,
    followed: (() -> WordRef?)?,
    revealFollowed: () -> Boolean,
    textPage: CurrentTextPage?,
) {
    // Keeps showing the last page while the texts of a new selection load, instead of flashing a spinner.
    val load by produceState<PageLoad>(PageLoad.Loading, number, choice, loadPage) {
        value =
            loadPage(number, choice.sources)
                ?.let {
                    PageLoad.Loaded(tafsirRows(it, choice.sources, choice.quranTextOnly), choice.quranTextOnly, it)
                }
                ?: PageLoad.Failed
    }
    // Fully drawn once the first rows (or the failure) replace the spinner.
    if (reportsFirstDraw) ReportFullyDrawnWhen(load != PageLoad.Loading)
    when (val loaded = load) {
        PageLoad.Loading -> {
            Loading()
        }

        PageLoad.Failed -> {
            LoadFailed(contentPadding)
        }

        is PageLoad.Loaded -> {
            TafsirRows(
                page = number,
                loaded = loaded,
                zoom = zoom,
                current = current,
                selectedAyahs = selectedAyahs,
                foundAyah = foundAyah,
                contentPadding = contentPadding,
                presses = presses,
                onOpenPicker = onOpenPicker,
                followed = followed,
                revealFollowed = revealFollowed,
                textPage = textPage,
            )
        }
    }
}

/** Scrolls to the ayah a search found on this page, [found]. */
@Composable
private fun ScrollToFound(
    listState: LazyListState,
    rows: List<TafsirRow>,
    found: AyahKey?,
) {
    LaunchedEffect(found) {
        // The rows are the list's items one for one, tafsir parts included, so a row's index is its item's.
        val index = rows.indexOfFirst { it is TafsirRow.Ayah && it.ayah.key == found }
        if (index >= 0) listState.scrollToItem(index)
    }
}

@Composable
private fun TafsirRows(
    page: Int,
    loaded: PageLoad.Loaded,
    zoom: TextZoom,
    current: Boolean,
    selectedAyahs: AyahSpan?,
    foundAyah: AyahKey?,
    contentPadding: PaddingValues,
    presses: AyahPresses,
    onOpenPicker: () -> Unit,
    followed: (() -> WordRef?)?,
    revealFollowed: () -> Boolean,
    textPage: CurrentTextPage?,
) {
    val listState = rememberLazyListState()
    if (current) CurrentPage(listState, loaded.rows, zoom, textPage)
    val following = rememberFollowedWord(listState, loaded.rows, followed, reveal = revealFollowed, contentPadding)
    // Read here, so a step of the size recomposes the items on screen and no others.
    val scale = zoom.scale * textBase(LocalWindowShape.current)
    ScrollToFound(listState, loaded.rows, foundAyah)
    // Once for the page, not once per item: every ayah and every Quran quotation in the tafsirs uses it.
    val hafs = rememberPackFont(PackFont.HAFS)
    val styles = rememberStudyTextStyles(hafs)
    val marks = rememberTafsirPageMarks(page)
    val annotator = rememberPageAnnotator(page, loaded.page, current)
    val toolbarBottom = contentPadding.calculateBottomPadding() + 16.dp
    val toolbarRoom = annotationToolbarRoom(annotator, toolbarBottom)
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            // On the list, not around the toolbar: its buttons act on the selection they would otherwise close.
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(bottom = toolbarRoom)
                    .detectTapsOutside(annotator::tapInList)
                    .tapsBetweenAyahs(presses.tap),
            contentPadding = contentPadding,
        ) {
            items(loaded.rows, key = { it.key }, contentType = { it.contentType() }) { row ->
                when (row) {
                    TafsirRow.NoneChosen -> {
                        NoneChosen(onOpenPicker)
                    }

                    is TafsirRow.PageStart -> {
                        PageStart(row.page, scale)
                    }

                    is TafsirRow.SurahTitle -> {
                        SurahTitle(page, row.surah, scale, presses)
                    }

                    is TafsirRow.Basmala -> {
                        Basmala(row.text, hafs, loaded.largeAyahs, scale)
                    }

                    is TafsirRow.Ayah -> {
                        AyahText(
                            page,
                            row.ayah.key,
                            row.ayah.text,
                            hafs,
                            selectedAyahs != null && row.ayah.key in selectedAyahs,
                            loaded.largeAyahs,
                            zoom,
                            presses,
                            followed = following,
                        )
                    }

                    is TafsirRow.OfTafsir -> {
                        TafsirCardRow(row, marks, styles, annotator, scale)
                    }
                }
            }
        }
        BottomToolbar(annotator, toolbarBottom)
    }
    AnnotationSheets(annotator)
}

/**
 * The page on screen keeps the line under the fingers in place while they pinch, and its list is the one the reader's
 * automatic scroll and the recitation move ([CurrentTextPage]).
 */
@Composable
private fun CurrentPage(
    listState: LazyListState,
    rows: List<TafsirRow>,
    zoom: TextZoom,
    textPage: CurrentTextPage?,
) {
    KeepUnderPinch(listState, zoom)
    if (textPage == null) return
    DisposableEffect(textPage, listState, rows) {
        textPage.rows = rows
        textPage.list = listState
        onDispose { if (textPage.list === listState) textPage.list = null }
    }
}

/** A row of a tafsir's card: its top, a part of its text, or the line saying there is none. */
@Composable
private fun TafsirCardRow(
    row: TafsirRow.OfTafsir,
    marks: TafsirPageMarks,
    styles: StudyTextStyles,
    annotator: TafsirAnnotator,
    scale: Float,
) {
    when (row) {
        is TafsirRow.TafsirName -> TafsirSlice(first = true, last = false) { TafsirHeader(row, marks, scale) }
        is TafsirRow.TafsirPart -> TafsirPartSlice(row, styles, annotator, scale)
        is TafsirRow.NoText -> NoTextCard(scale)
    }
}

/** A part of a tafsir's text, in its slice of the card, highlighted and annotated. */
@Composable
private fun TafsirPartSlice(
    row: TafsirRow.TafsirPart,
    styles: StudyTextStyles,
    annotator: TafsirAnnotator,
    scale: Float,
) {
    TafsirSlice(first = false, last = row.last) {
        // The text keeps its distance from the source's name above it.
        val afterName = row.part is StudyCardPart.Text && row.part.index == 0
        // A part can be selected and copied on its own: the parts are separate items of the list, which a selection
        // cannot run across. The card's «…» copies the whole tafsir.
        SelectionContainer {
            AnnotatedStudyPart(
                part = row.part,
                styles = styles,
                entry = annotator.entries[EntryKey(row.ayah, row.source.id)],
                annotator = annotator,
                modifier = Modifier.padding(top = if (afterName) 8.dp else 0.dp),
                scale = scale,
            )
        }
    }
}

/**
 * The top of a tafsir's card: the source's name, its marks on the left ([TafsirCardMarks]) and the reader's note on
 * it, at the pinched size.
 */
@Composable
private fun TafsirHeader(
    row: TafsirRow.TafsirName,
    pageMarks: TafsirPageMarks,
    scale: Float,
) {
    val marks = pageMarks.saved(row.ayah, row.source.id)
    val title = row.source.title()
    val target =
        remember(row, title) { TafsirTarget(row.ayah, row.source.id, title, row.text, row.ayahText) }
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { TafsirName(row.source, scale) }
            // Pulled out to the card's edge, so the icons line up with its text rather than with their touch targets.
            Row(Modifier.offset(x = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                TafsirCardMarks(target, marks, pageMarks.bookmark(row.ayah, row.source.id))
            }
        }
        TafsirNote(target, marks, Modifier.padding(bottom = 4.dp), scale)
    }
}

@Composable
private fun NoneChosen(onOpenPicker: () -> Unit) {
    TafsirCard(Modifier.padding(top = 16.dp)) {
        Text(
            text = stringResource(Res.string.study_tafsir_mode_none_chosen),
            fontSize = 16.sp,
            color = AyWaBayanThemeTokens.colors.secondaryText,
        )
        TextButton(shapes = ButtonDefaults.shapes(), onClick = onOpenPicker) {
            Text(
                text = stringResource(Res.string.study_tafsir_picker_title),
                color = AyWaBayanThemeTokens.colors.tint,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** A tafsir card in one piece: the prompt to choose a tafsir, or the line saying an ayah has none. */
@Composable
internal fun TafsirCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    TafsirSlice(first = true, last = true, modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
    }
}

/** A slice of a tafsir card ([CardSlice]) on the page, 12 dp from its sides and 8 dp above the next card. */
@Composable
private fun TafsirSlice(
    first: Boolean,
    last: Boolean,
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    CardSlice(
        first = first,
        last = last,
        color = AyWaBayanThemeTokens.colors.quranSecondaryBackground,
        modifier = modifier.padding(horizontal = 12.dp).padding(bottom = if (last) 8.dp else 0.dp),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}
