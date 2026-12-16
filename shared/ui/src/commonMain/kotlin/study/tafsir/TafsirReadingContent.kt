package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.ui.designsystem.ReportFullyDrawnWhen
import com.haithamassoli.aywabayan.ui.designsystem.components.CardSlice
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_irab
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_ayah_actions
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_no_text
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_none_chosen
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_page_failed
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_surah
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_title_more
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_nozool
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_title
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_quran_text
import com.haithamassoli.aywabayan.ui.study.StudyCardPart
import com.haithamassoli.aywabayan.ui.study.StudyCardPartText
import com.haithamassoli.aywabayan.ui.study.rememberStudyTextStyles
import org.jetbrains.compose.resources.stringResource

/**
 * The reader's tafsir mode, in the Ayah app's style: the same right-to-left pager over the 604 pages as the
 * mushaf (it shares the reader's [PagerState], so switching modes keeps the page), each page a scrolling list of
 * its ayahs, every ayah followed by the chosen tafsirs in the reader's order. A long press on an ayah opens its
 * actions sheet, as on the mushaf page.
 *
 * @param choice the chosen tafsirs in the reader's order, or the Quran text alone; `null` until read.
 * @param loadPage reads a page with the texts of the given sources; `null` when it cannot be read.
 * @param selectedAyah the long-pressed ayah, highlighted while its sheet is open.
 * @param foundAyah the ayah a search result opened; the page that holds it scrolls to it.
 * @param contentPadding room for the reader's bars, which stay over the list.
 */
@Composable
internal fun TafsirReadingPager(
    state: PagerState,
    choice: TafsirModeChoice?,
    loadPage: suspend (number: Int, sources: List<TafsirSource>) -> TafsirPage?,
    selectedAyah: AyahKey?,
    foundAyah: AyahKey?,
    contentPadding: PaddingValues,
    onLongPressAyah: (page: Int, ayah: AyahKey) -> Unit,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ambientDirection = LocalLayoutDirection.current
    // The page the reader opened on reports the end of startup; read without observing, so turning pages does not
    // recompose the pager.
    val firstPage = remember(state) { Snapshot.withoutReadObservation { state.currentPage } + 1 }
    // Read right to left like the mushaf pager, whatever the ambient direction; the pages get it back.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        HorizontalPager(
            state = state,
            modifier = modifier.fillMaxSize().background(AyWaBayanThemeTokens.colors.quranBackground),
            beyondViewportPageCount = 1,
            key = { it },
        ) { index ->
            val number = index + 1
            CompositionLocalProvider(LocalLayoutDirection provides ambientDirection) {
                if (choice == null) {
                    Loading()
                } else {
                    TafsirPageContent(
                        number = number,
                        choice = choice,
                        loadPage = loadPage,
                        selectedAyah = selectedAyah,
                        foundAyah = foundAyah,
                        contentPadding = contentPadding,
                        reportsFirstDraw = number == firstPage,
                        onLongPressAyah = { onLongPressAyah(number, it) },
                        onOpenPicker = onOpenPicker,
                    )
                }
            }
        }
    }
}

private sealed interface PageLoad {
    data object Loading : PageLoad

    data object Failed : PageLoad

    /** [largeAyahs] goes with the rows, so the ayahs keep their size until the rows of a new choice replace them. */
    data class Loaded(
        val rows: List<TafsirRow>,
        val largeAyahs: Boolean,
    ) : PageLoad
}

@Composable
private fun TafsirPageContent(
    number: Int,
    choice: TafsirModeChoice,
    loadPage: suspend (number: Int, sources: List<TafsirSource>) -> TafsirPage?,
    selectedAyah: AyahKey?,
    foundAyah: AyahKey?,
    contentPadding: PaddingValues,
    reportsFirstDraw: Boolean,
    onLongPressAyah: (AyahKey) -> Unit,
    onOpenPicker: () -> Unit,
) {
    // Keeps showing the last page while the texts of a new selection load, instead of flashing a spinner.
    val load by produceState<PageLoad>(PageLoad.Loading, number, choice, loadPage) {
        value =
            loadPage(number, choice.sources)
                ?.let { PageLoad.Loaded(tafsirRows(it, choice.sources, choice.quranTextOnly), choice.quranTextOnly) }
                ?: PageLoad.Failed
    }
    // Fully drawn once the first rows (or the failure) replace the spinner.
    if (reportsFirstDraw) ReportFullyDrawnWhen(load != PageLoad.Loading)
    when (val current = load) {
        PageLoad.Loading -> {
            Loading()
        }

        PageLoad.Failed -> {
            Box(Modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(Res.string.study_tafsir_mode_page_failed),
                    color = AyWaBayanThemeTokens.colors.secondaryText,
                )
            }
        }

        is PageLoad.Loaded -> {
            TafsirRows(
                rows = current.rows,
                largeAyahs = current.largeAyahs,
                selectedAyah = selectedAyah,
                foundAyah = foundAyah,
                contentPadding = contentPadding,
                onLongPressAyah = onLongPressAyah,
                onOpenPicker = onOpenPicker,
            )
        }
    }
}

@Composable
private fun TafsirRows(
    rows: List<TafsirRow>,
    largeAyahs: Boolean,
    selectedAyah: AyahKey?,
    foundAyah: AyahKey?,
    contentPadding: PaddingValues,
    onLongPressAyah: (AyahKey) -> Unit,
    onOpenPicker: () -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(foundAyah) {
        // The rows are the list's items one for one, tafsir parts included, so a row's index is its item's.
        val index = rows.indexOfFirst { it is TafsirRow.Ayah && it.ayah.key == foundAyah }
        if (index >= 0) listState.scrollToItem(index)
    }
    // Once for the page, not once per item: every ayah and every Quran quotation in the tafsirs uses it.
    val hafs = rememberPackFont(PackFont.HAFS)
    val styles = rememberStudyTextStyles(hafs)
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        items(rows, key = { it.key }, contentType = { it.contentType() }) { row ->
            when (row) {
                TafsirRow.NoneChosen -> {
                    NoneChosen(onOpenPicker)
                }

                is TafsirRow.SurahTitle -> {
                    SurahTitle(row.surah)
                }

                is TafsirRow.Ayah -> {
                    AyahText(row.ayah.key, row.ayah.text, hafs, row.ayah.key == selectedAyah, largeAyahs) {
                        onLongPressAyah(row.ayah.key)
                    }
                }

                is TafsirRow.TafsirName -> {
                    TafsirSlice(first = true, last = false) {
                        Text(
                            text = row.source.title(),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AyWaBayanThemeTokens.colors.tint,
                        )
                    }
                }

                is TafsirRow.TafsirPart -> {
                    TafsirSlice(row.first, row.last) {
                        // The text keeps its distance from the source's name above it.
                        val afterName = row.part is StudyCardPart.Text && row.part.index == 0 && !row.first
                        StudyCardPartText(row.part, styles, Modifier.padding(top = if (afterName) 8.dp else 0.dp))
                    }
                }

                is TafsirRow.NoText -> {
                    TafsirCard {
                        Text(
                            text = stringResource(Res.string.study_tafsir_mode_no_text),
                            fontSize = 15.sp,
                            color = AyWaBayanThemeTokens.colors.secondaryText,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        LoadingIndicator(color = AyWaBayanThemeTokens.colors.tint)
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

@Composable
private fun SurahTitle(surah: Int) {
    val name = Surahs.get(surah)?.nameArabic ?: return
    Text(
        text = stringResource(Res.string.study_tafsir_mode_surah, name),
        fontSize = 22.sp,
        fontWeight = FontWeight.SemiBold,
        color = AyWaBayanThemeTokens.colors.quranHeaderText,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 4.dp),
    )
}

/**
 * The ayah in the Hafs font, ending with its number as the mushaf's medallion (see
 * [com.haithamassoli.aywabayan.ui.study.AyahCard]), on the page background as in the Ayah app. Without its text,
 * the ayah is named instead. [large] when the ayahs are the whole page (the Quran text alone). The sizes are in
 * `sp`, so the text grows with the system's font size, which is what the picker promises for the Quran text.
 */
@Composable
private fun AyahText(
    key: AyahKey,
    text: String?,
    hafs: FontFamily?,
    selected: Boolean,
    large: Boolean,
    onLongPress: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val actionsLabel = stringResource(Res.string.study_tafsir_mode_ayah_actions)
    val modifier =
        Modifier
            .fillMaxWidth()
            .pointerInput(key) { detectTapGestures(onLongPress = { onLongPress() }) }
            // The long press is the way to the ayah's actions; screen readers get it as an action.
            .semantics { onLongClick(label = actionsLabel) { true.also { onLongPress() } } }
            // The selection is a rounded card in line with the tafsir cards, 12 dp from the sides; the text keeps
            // its 24 dp from the edge of the screen.
            .padding(horizontal = 12.dp)
            .background(
                if (selected) colors.quranSelection else Color.Transparent,
                MaterialTheme.shapes.large,
            )
            // Without tafsir cards between them, the ayahs need less room to stand apart.
            .padding(horizontal = 12.dp, vertical = if (large) 12.dp else 20.dp)
    if (text == null) {
        Text(text = key.arabicReference(), fontSize = 18.sp, color = colors.secondaryText, modifier = modifier)
    } else {
        Text(
            text = "$text ${key.ayah.toArabicIndicDigits()}",
            fontFamily = hafs,
            fontSize = if (large) 28.sp else 24.sp,
            lineHeight = if (large) 56.sp else 48.sp,
            color = colors.text,
            modifier = modifier,
        )
    }
}

/** A tafsir card in one piece: the prompt to choose a tafsir, or the line saying an ayah has none. */
@Composable
private fun TafsirCard(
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

/** The name of a source as the picker and the cards show it. */
@Composable
internal fun TafsirSource.title(): String =
    when (this) {
        is TafsirSource.Book -> book.nameArabic
        TafsirSource.Irab -> stringResource(Res.string.study_tafsir_irab)
        TafsirSource.Nozool -> stringResource(Res.string.study_tafsir_nozool)
    }

/**
 * The bar's title in the tafsir mode: «نص القرآن» for the Quran text alone, the first chosen tafsir and how many
 * more follow it («المختصر +٢»), or a call to choose when none is.
 */
@Composable
internal fun tafsirModeTitle(choice: TafsirModeChoice): String {
    val sources = choice.sources
    return when {
        choice.quranTextOnly -> {
            stringResource(Res.string.study_tafsir_quran_text)
        }

        sources.isEmpty() -> {
            stringResource(Res.string.study_tafsir_picker_title)
        }

        sources.size == 1 -> {
            sources.first().title()
        }

        else -> {
            val more = (sources.size - 1).toArabicIndicDigits()
            stringResource(Res.string.study_tafsir_mode_title_more, sources.first().title(), more)
        }
    }
}
