package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.SurahInfo
import com.haithamassoli.aywabayan.core.practice.Reciter
import com.haithamassoli.aywabayan.core.search.searchSurahs
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.ListSearchField
import com.haithamassoli.aywabayan.ui.designsystem.components.NumberTile
import com.haithamassoli.aywabayan.ui.designsystem.components.localizedLabel
import com.haithamassoli.aywabayan.ui.designsystem.rememberIndicatorClock
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_now
import com.haithamassoli.aywabayan.ui.resources.listening_remove_failed
import com.haithamassoli.aywabayan.ui.resources.listening_stopped_at
import com.haithamassoli.aywabayan.ui.resources.listening_surah_none
import com.haithamassoli.aywabayan.ui.resources.listening_surah_search
import com.haithamassoli.aywabayan.ui.resources.listening_surah_search_hint
import org.jetbrains.compose.resources.stringResource

/**
 * Every surah, opened at the one being recited, with where each one would start again. A name or a number finds one
 * as the reader's search does, whatever the hamza, the tashkeel or the digits typed. The button at the end of a row
 * downloads that surah in the voice chosen, which stands under the sheet's title.
 */
@Composable
internal fun SurahList(
    state: ListeningState,
    controller: ListeningController,
    title: @Composable () -> Unit,
    play: (Int) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    // Nothing of an excerpt is a place in the list: it opens at the surah left for one.
    val current = state.ownSurah
    val own = state.excerpt == null
    // Any choice made in the list closes it, so only the recitation moving on to another surah changes these:
    // the surah it finished is no longer left part way.
    val remembered = remember(current) { controller.rememberedAyahs() }
    DownloadableSurahs(state.reciter, state, controller, title, first = current) { surah, download, place, press ->
        val playing = own && surah.number == current && state.playing
        SurahRow(
            surah,
            surahNote(surah.number, state, remembered),
            download,
            selected = own && surah.number == current,
            place,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (playing) Equalizer(MaterialTheme.colorScheme.primary)
                    SurahDownloadButton(surah, download, press)
                }
            },
        ) {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            play(surah.number)
        }
    }
}

/**
 * «اختيار سور» of a reciter in «التلاوات المحفوظة»: the same list for that voice, without changing the one being
 * heard. Nothing plays from here, so the whole row is the download's button.
 */
@Composable
internal fun SurahPicker(
    reciter: Reciter,
    state: ListeningState,
    controller: ListeningController,
    title: @Composable () -> Unit,
) {
    DownloadableSurahs(reciter, state, controller, title, first = 1) { surah, download, place, press ->
        SurahRow(
            surah,
            SurahNote.Details,
            download,
            selected = null,
            place,
            trailing = { SurahDownloadMark(surah, download) },
            onClick = press,
        )
    }
}

/** Where a row stands in its list, for its corners. */
private class RowPlace(
    val index: Int,
    val count: Int,
)

/**
 * The [title], whose voice it is, the search and the surahs it finds, opened at [first]. [row] draws one with
 * [reciter]'s download of it, and calls `press` to download it, stop it, or delete it once the reader confirms.
 */
@Composable
private fun DownloadableSurahs(
    reciter: Reciter,
    state: ListeningState,
    controller: ListeningController,
    title: @Composable () -> Unit,
    first: Int,
    row: @Composable (surah: SurahInfo, download: SurahDownload, place: RowPlace, press: () -> Unit) -> Unit,
) {
    val field = rememberTextFieldState()
    val query = field.text.toString()
    val surahs = remember(query, reciter) { searchSurahs(query).filter { reciter.recites(it.number) } }
    val downloads = state.download(reciter)
    var removing by remember { mutableStateOf<SurahInfo?>(null) }
    // The row of [first], or where it would be in a voice that does not have it.
    val start = remember(reciter) { (reciter.surahs.count { it < first } - CONTEXT_ROWS).coerceAtLeast(0) }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = start)
    // Every letter typed changes the matches, and the best ones are at the top.
    LaunchedEffect(query) { list.scrollToItem(if (query.isEmpty()) start else 0) }
    SearchedList(
        head = {
            title()
            VoiceLine(reciter)
            SurahSearch(field, downloads.removalFailed)
        },
        gap = 12.dp,
        // The number of a surah, its name and its download.
        listWidth = 280.dp,
    ) {
        LazyColumn(
            state = list,
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            contentPadding = PaddingValues(bottom = 8.dp),
        ) {
            if (surahs.isEmpty()) {
                item {
                    Text(
                        stringResource(Res.string.listening_surah_none),
                        Modifier.fillMaxWidth().padding(vertical = 24.dp).semantics {
                            liveRegion = LiveRegionMode.Polite
                        },
                        color = AyWaBayanThemeTokens.colors.secondaryText,
                    )
                }
            }
            itemsIndexed(surahs, key = { _, surah -> surah.number }) { index, surah ->
                val download = downloads.surah(surah.number)
                row(surah, download, RowPlace(index, surahs.size)) {
                    when (download) {
                        is SurahDownload.Missing -> controller.download(reciter, surah.number)
                        SurahDownload.Saved -> removing = surah
                        else -> controller.cancelDownload(reciter, surah.number)
                    }
                }
            }
        }
    }
    removing?.let { surah ->
        SurahRemovalDialog(surah, reciter, dismiss = { removing = null }) {
            controller.removeDownload(reciter, surah.number)
        }
    }
}

/** The search over the surahs, and under it that one could not be deleted. */
@Composable
private fun SurahSearch(
    field: TextFieldState,
    removalFailed: Boolean,
) {
    ListSearchField(
        field,
        stringResource(Res.string.listening_surah_search),
        stringResource(Res.string.listening_surah_search_hint),
    )
    if (removalFailed) {
        Text(
            stringResource(Res.string.listening_remove_failed),
            Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.error,
        )
    }
}

/**
 * The surah's own note, unless its download has something to say in its place. [selected] is null in a list that
 * chooses nothing: its rows are buttons, not radio buttons that a screen reader calls unselected.
 */
@Composable
private fun SurahRow(
    surah: SurahInfo,
    note: SurahNote,
    download: SurahDownload,
    selected: Boolean?,
    place: RowPlace,
    trailing: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val chosen = selected == true
    val shapes = ListItemDefaults.segmentedShapes(place.index, place.count)
    val number = @Composable { NumberTile(surah.number.toArabicIndicDigits(), chosen) }
    val details =
        @Composable {
            val downloading = download.note()
            Text(
                downloading ?: note.text(surah),
                color =
                    when {
                        download == SurahDownload.Missing(failed = true) -> MaterialTheme.colorScheme.error
                        downloading == null && note == SurahNote.Details -> noteColor(chosen)
                        else -> noteAccent(chosen)
                    },
            )
        }
    val name = @Composable { Text(surah.nameArabic, style = MaterialTheme.typography.titleMediumEmphasized) }
    if (selected == null) {
        SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            verticalAlignment = Alignment.CenterVertically,
            leadingContent = number,
            trailingContent = trailing,
            supportingContent = details,
            colors = optionColors(),
            content = name,
        )
    } else {
        SegmentedListItem(
            selected = selected,
            onClick = onClick,
            shapes = shapes,
            verticalAlignment = Alignment.CenterVertically,
            leadingContent = number,
            trailingContent = trailing,
            supportingContent = details,
            colors = optionColors(),
            content = name,
        )
    }
}

@Composable
private fun SurahNote.text(surah: SurahInfo): String =
    when (this) {
        is SurahNote.Now -> {
            stringResource(Res.string.listening_now, ayah.toArabicIndicDigits())
        }

        is SurahNote.StoppedAt -> {
            stringResource(Res.string.listening_stopped_at, ayah.toArabicIndicDigits())
        }

        SurahNote.Details -> {
            "${surah.revelationPlace.localizedLabel()} · ${ayahCount(surah.ayahCount)}"
        }
    }

/**
 * Three bars that rise and fall while the voice is heard; with reduced motion they stand still at uneven heights.
 * The row's words already say it.
 */
@Composable
internal fun Equalizer(color: Color) {
    val clock = rememberIndicatorClock()
    // Its own layer: without one each step of the bars redrew the row they stand in.
    Canvas(Modifier.size(18.dp).graphicsLayer().clearAndSetSemantics {}) {
        val width = size.width / (BARS * 2 - 1)
        repeat(BARS) { bar ->
            val height = size.height * if (clock == null) Resting[bar] else level(bar, clock())
            drawRoundRect(
                color,
                Offset(bar * width * 2, size.height - height),
                Size(width, height),
                CornerRadius(width / 2),
            )
        }
    }
}

/** How high [bar] stands after [seconds]: up in one beat and down in the next, each a third of a beat after the last. */
private fun level(
    bar: Int,
    seconds: Float,
): Float {
    val beats = (seconds / BEAT_SECONDS - bar.toFloat() / BARS).coerceAtLeast(0f)
    val way = beats % 2
    return LOW + (1 - LOW) * FastOutSlowInEasing.transform(if (way > 1) 2 - way else way)
}

/** Rows above the current surah left in view, so it is not pinned to the top edge. */
private const val CONTEXT_ROWS = 2
private const val BARS = 3
private const val BEAT_SECONDS = 0.45f
private const val LOW = 0.35f
private val Resting = listOf(0.6f, 1f, 0.8f)
