package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.ui.designsystem.KeepUnderPinch
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.ReportFullyDrawnWhen
import com.haithamassoli.aywabayan.ui.designsystem.TextZoom
import com.haithamassoli.aywabayan.ui.designsystem.pinchToZoomText
import com.haithamassoli.aywabayan.ui.designsystem.textBase
import com.haithamassoli.aywabayan.ui.designsystem.textZoomPreview
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import com.haithamassoli.aywabayan.ui.reader.rendering.AyahSpan
import kotlinx.coroutines.flow.first

/**
 * The vertical text mushaf: the whole Quran in one list ([ColumnRows]), a page's number standing where its page
 * starts, scrolled as one text. Presses, the pinch and the recited word are those of its horizontal pages
 * ([TafsirReadingPager]).
 *
 * @param column where the reader is in it, which the reader's bars, index and search also move.
 * @param read the rows, if they were read before.
 * @param load reads the rows; `null` when they cannot be read.
 * @param scrollTo an ayah long-pressed on the mushaf page beside the text: the text goes to it.
 */
@Composable
internal fun TextColumnContent(
    column: TextColumn,
    read: () -> ColumnRows?,
    load: suspend () -> ColumnRows?,
    zoom: TextZoom,
    selectedAyahs: AyahSpan?,
    scrollTo: AyahKey?,
    contentPadding: PaddingValues,
    presses: AyahPresses,
    onPinch: () -> Unit,
    followed: (() -> WordRef?)?,
) {
    // Rows read before are shown in the first frame: coming back from another mode has nothing to wait for.
    val shown = remember(column) { read()?.also(column::show) != null }
    val rowsLoad by rememberUpdatedState(load)
    var failed by remember(column) { mutableStateOf(false) }
    LaunchedEffect(column) {
        if (shown) return@LaunchedEffect
        val rows = rowsLoad()
        if (rows == null) failed = true else column.show(rows)
    }
    val haptics = LocalHapticFeedback.current
    val pinched by rememberUpdatedState(onPinch)
    val rows = column.rows
    val list = column.list
    ReportFullyDrawnWhen(rows != null || failed)
    Box(
        Modifier
            .fillMaxSize()
            .background(AyWaBayanThemeTokens.colors.quranBackground)
            // Before the preview's layer, so that the fingers are measured on the text as laid out.
            .pinchToZoomText(
                zoom = zoom,
                canStart = { true },
                onStep = { haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) },
                onPinched = { pinched() },
            ).textZoomPreview(zoom),
    ) {
        when {
            rows != null && list != null -> {
                ColumnList(column, rows, list, zoom, selectedAyahs, contentPadding, presses, followed)
                LaunchedEffect(column, rows, scrollTo) { scrollTo?.let { column.reveal(it) } }
            }

            failed -> {
                LoadFailed(contentPadding)
            }

            else -> {
                Loading()
            }
        }
    }
}

@Composable
private fun ColumnList(
    column: TextColumn,
    rows: ColumnRows,
    list: LazyListState,
    zoom: TextZoom,
    selectedAyahs: AyahSpan?,
    contentPadding: PaddingValues,
    presses: AyahPresses,
    followed: (() -> WordRef?)?,
) {
    KeepUnderPinch(list, zoom)
    LaunchedEffect(column, list) {
        snapshotFlow { list.layoutInfo.visibleItemsInfo.isNotEmpty() }.first { it }
        column.land()
    }
    val following = rememberFollowedInColumn(column, rows, list, followed, contentPadding)
    // Read here, so a step of the size recomposes the items on screen and no others.
    val scale = zoom.scale * textBase(LocalWindowShape.current)
    val hafs = rememberPackFont(PackFont.HAFS)
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize().tapsBetweenAyahs(presses.tap),
        contentPadding = contentPadding,
    ) {
        items(
            count = rows.rows.size,
            key = { rows.rows[it].key },
            contentType = { rows.rows[it].contentType() },
        ) { index ->
            when (val row = rows.rows[index]) {
                is TafsirRow.PageStart -> {
                    PageStart(row.page, scale)
                }

                is TafsirRow.SurahTitle -> {
                    SurahTitle(rows.pageOf(index), row.surah, scale, presses)
                }

                is TafsirRow.Basmala -> {
                    Basmala(row.text, hafs, large = true, scale)
                }

                is TafsirRow.Ayah -> {
                    val ayah = row.ayah.key
                    AyahText(
                        page = rows.pageOf(index),
                        key = ayah,
                        text = row.ayah.text,
                        hafs = hafs,
                        selected = selectedAyahs != null && ayah in selectedAyahs,
                        large = true,
                        zoom = zoom,
                        presses = presses,
                        followed = following,
                    )
                }

                // Never in the column ([ColumnRows]).
                TafsirRow.NoneChosen, is TafsirRow.OfTafsir -> {}
            }
        }
    }
}
