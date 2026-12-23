package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.SurahInfo
import com.haithamassoli.aywabayan.core.search.searchSurahs
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.InitialTile
import com.haithamassoli.aywabayan.ui.designsystem.components.ListSearchField
import com.haithamassoli.aywabayan.ui.designsystem.components.localizedLabel
import com.haithamassoli.aywabayan.ui.designsystem.rememberReducedMotion
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_now
import com.haithamassoli.aywabayan.ui.resources.listening_stopped_at
import com.haithamassoli.aywabayan.ui.resources.listening_surah_none
import com.haithamassoli.aywabayan.ui.resources.listening_surah_search
import com.haithamassoli.aywabayan.ui.resources.listening_surah_search_hint
import org.jetbrains.compose.resources.stringResource

/**
 * Every surah, opened at the one being recited, with where each one would start again. A name or a number finds one
 * as the reader's search does, whatever the hamza, the tashkeel or the digits typed.
 */
@Composable
internal fun SurahList(
    state: ListeningState,
    controller: ListeningController,
    play: (Int) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val field = rememberTextFieldState()
    val query = field.text.toString()
    val surahs = remember(query) { searchSurahs(query) }
    val current = state.key.surah
    // Any choice made in the list closes it, so only the recitation moving on to another surah changes these:
    // the surah it finished is no longer left part way.
    val remembered = remember(current) { controller.rememberedAyahs() }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (current - 1 - CONTEXT_ROWS).coerceAtLeast(0))
    // Every letter typed changes the matches, and the best ones are at the top.
    LaunchedEffect(query) {
        if (query.isEmpty()) list.scrollToItem((current - 1 - CONTEXT_ROWS).coerceAtLeast(0)) else list.scrollToItem(0)
    }
    // The keyboard opens over the sheet: the list ends above it, so its last matches can be reached.
    Column(Modifier.imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ListSearchField(
            field,
            stringResource(Res.string.listening_surah_search),
            stringResource(Res.string.listening_surah_search_hint),
        )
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
                SurahRow(
                    surah,
                    surahNote(surah.number, state.key, state.playing, remembered),
                    selected = surah.number == current,
                    playing = surah.number == current && state.playing,
                    index = index,
                    count = surahs.size,
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    play(surah.number)
                }
            }
        }
    }
}

@Composable
private fun SurahRow(
    surah: SurahInfo,
    note: SurahNote,
    selected: Boolean,
    playing: Boolean,
    index: Int,
    count: Int,
    play: () -> Unit,
) {
    SegmentedListItem(
        selected = selected,
        onClick = play,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        leadingContent = { InitialTile(surah.number.toArabicIndicDigits(), selected) },
        trailingContent = if (playing) ({ Equalizer(MaterialTheme.colorScheme.primary) }) else null,
        supportingContent = {
            val text =
                when (note) {
                    is SurahNote.Now -> {
                        stringResource(Res.string.listening_now, note.ayah.toArabicIndicDigits())
                    }

                    is SurahNote.StoppedAt -> {
                        stringResource(Res.string.listening_stopped_at, note.ayah.toArabicIndicDigits())
                    }

                    SurahNote.Details -> {
                        "${surah.revelationPlace.localizedLabel()} · ${ayahCount(surah.ayahCount)}"
                    }
                }
            Text(text, color = if (note == SurahNote.Details) noteColor(selected) else noteAccent(selected))
        },
        colors = optionColors(),
    ) {
        Text(surah.nameArabic, style = MaterialTheme.typography.titleMediumEmphasized)
    }
}

/**
 * Three bars that rise and fall while the voice is heard; with reduced motion they stand still at uneven heights.
 * The row's words already say it.
 */
@Composable
private fun Equalizer(color: Color) {
    val bars: List<() -> Float> =
        if (rememberReducedMotion()) {
            Resting.map { level -> { level } }
        } else {
            val motion = rememberInfiniteTransition()
            List(BARS) { bar ->
                motion.animateFloat(
                    initialValue = LOW,
                    targetValue = 1f,
                    animationSpec =
                        infiniteRepeatable(
                            tween(BEAT_MILLIS),
                            RepeatMode.Reverse,
                            StartOffset(bar * BEAT_MILLIS / BARS),
                        ),
                )
            }.map { level -> { level.value } }
        }
    Canvas(Modifier.size(18.dp).clearAndSetSemantics {}) {
        val width = size.width / (BARS * 2 - 1)
        bars.forEachIndexed { bar, level ->
            val height = size.height * level()
            drawRoundRect(
                color,
                Offset(bar * width * 2, size.height - height),
                Size(width, height),
                CornerRadius(width / 2),
            )
        }
    }
}

/** Rows above the current surah left in view, so it is not pinned to the top edge. */
private const val CONTEXT_ROWS = 2
private const val BARS = 3
private const val BEAT_MILLIS = 450
private const val LOW = 0.35f
private val Resting = listOf(0.6f, 1f, 0.8f)
