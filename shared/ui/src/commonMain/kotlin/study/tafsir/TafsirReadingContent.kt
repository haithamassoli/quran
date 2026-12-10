package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.pack.PackFont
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
import com.haithamassoli.aywabayan.ui.study.StudyTextBlock
import org.jetbrains.compose.resources.stringResource

/**
 * The reader's tafsir mode, in the Ayah app's style: the same right-to-left pager over the 604 pages as the
 * mushaf (it shares the reader's [PagerState], so switching modes keeps the page), each page a scrolling list of
 * its ayahs, every ayah followed by the chosen tafsirs in the reader's order. A long press on an ayah opens its
 * actions sheet, as on the mushaf page.
 *
 * @param sources the chosen tafsirs in the reader's order; `null` until read.
 * @param loadPage reads a page with the texts of the given sources; `null` when it cannot be read.
 * @param selectedAyah the long-pressed ayah, highlighted while its sheet is open.
 * @param foundAyah the ayah a search result opened; the page that holds it scrolls to it.
 * @param contentPadding room for the reader's bars, which stay over the list.
 */
@Composable
internal fun TafsirReadingPager(
    state: PagerState,
    sources: List<TafsirSource>?,
    loadPage: suspend (number: Int, sources: List<TafsirSource>) -> TafsirPage?,
    selectedAyah: AyahKey?,
    foundAyah: AyahKey?,
    contentPadding: PaddingValues,
    onLongPressAyah: (page: Int, ayah: AyahKey) -> Unit,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ambientDirection = LocalLayoutDirection.current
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
                if (sources == null) {
                    Loading()
                } else {
                    TafsirPageContent(
                        number = number,
                        sources = sources,
                        loadPage = loadPage,
                        selectedAyah = selectedAyah,
                        foundAyah = foundAyah,
                        contentPadding = contentPadding,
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

    data class Loaded(
        val rows: List<TafsirRow>,
    ) : PageLoad
}

@Composable
private fun TafsirPageContent(
    number: Int,
    sources: List<TafsirSource>,
    loadPage: suspend (number: Int, sources: List<TafsirSource>) -> TafsirPage?,
    selectedAyah: AyahKey?,
    foundAyah: AyahKey?,
    contentPadding: PaddingValues,
    onLongPressAyah: (AyahKey) -> Unit,
    onOpenPicker: () -> Unit,
) {
    // Keeps showing the last page while the texts of a new selection load, instead of flashing a spinner.
    val load by produceState<PageLoad>(PageLoad.Loading, number, sources, loadPage) {
        value = loadPage(number, sources)?.let { PageLoad.Loaded(tafsirRows(it, sources)) } ?: PageLoad.Failed
    }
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
            TafsirRows(current.rows, selectedAyah, foundAyah, contentPadding, onLongPressAyah, onOpenPicker)
        }
    }
}

@Composable
private fun TafsirRows(
    rows: List<TafsirRow>,
    selectedAyah: AyahKey?,
    foundAyah: AyahKey?,
    contentPadding: PaddingValues,
    onLongPressAyah: (AyahKey) -> Unit,
    onOpenPicker: () -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(foundAyah) {
        val index = rows.indexOfFirst { it is TafsirRow.Ayah && it.ayah.key == foundAyah }
        if (index >= 0) listState.scrollToItem(index)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        items(rows, key = { it.key }) { row ->
            when (row) {
                TafsirRow.NoneChosen -> {
                    NoneChosen(onOpenPicker)
                }

                is TafsirRow.SurahTitle -> {
                    SurahTitle(row.surah)
                }

                is TafsirRow.Ayah -> {
                    AyahText(row.ayah.key, row.ayah.text, row.ayah.key == selectedAyah) {
                        onLongPressAyah(row.ayah.key)
                    }
                }

                is TafsirRow.Tafsir -> {
                    TafsirCard(row.text, row.named)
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
        CircularProgressIndicator(color = AyWaBayanThemeTokens.colors.tint)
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
        TextButton(onClick = onOpenPicker) {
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
 * the ayah is named instead.
 */
@Composable
private fun AyahText(
    key: AyahKey,
    text: String?,
    selected: Boolean,
    onLongPress: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val actionsLabel = stringResource(Res.string.study_tafsir_mode_ayah_actions)
    val modifier =
        Modifier
            .fillMaxWidth()
            .background(if (selected) colors.quranSelection else Color.Transparent)
            .pointerInput(key) { detectTapGestures(onLongPress = { onLongPress() }) }
            // The long press is the way to the ayah's actions; screen readers get it as an action.
            .semantics { onLongClick(label = actionsLabel) { true.also { onLongPress() } } }
            .padding(horizontal = 24.dp, vertical = 20.dp)
    if (text == null) {
        Text(text = key.arabicReference(), fontSize = 18.sp, color = colors.secondaryText, modifier = modifier)
    } else {
        Text(
            text = "$text ${key.ayah.toArabicIndicDigits()}",
            fontFamily = rememberPackFont(PackFont.HAFS),
            fontSize = 24.sp,
            lineHeight = 48.sp,
            color = colors.text,
            modifier = modifier,
        )
    }
}

@Composable
private fun TafsirCard(
    text: TafsirText,
    named: Boolean,
) {
    TafsirCard {
        if (named) {
            Text(
                text = text.source.title(),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = AyWaBayanThemeTokens.colors.tint,
            )
        }
        StudyTextBlock(text.text)
    }
}

@Composable
private fun TafsirCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 8.dp),
        shape = CardShape,
        color = AyWaBayanThemeTokens.colors.quranSecondaryBackground,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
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
 * The bar's title in the tafsir mode: the first chosen tafsir, and how many more follow it («المختصر +٢»), or a
 * call to choose when none is.
 */
@Composable
internal fun tafsirModeTitle(sources: List<TafsirSource>): String {
    val first = sources.firstOrNull() ?: return stringResource(Res.string.study_tafsir_picker_title)
    return if (sources.size == 1) {
        first.title()
    } else {
        stringResource(Res.string.study_tafsir_mode_title_more, first.title(), (sources.size - 1).toArabicIndicDigits())
    }
}

private val CardShape = RoundedCornerShape(12.dp)
