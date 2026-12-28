package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.listening.Excerpt
import com.haithamassoli.aywabayan.core.listening.Excerpts
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.DeepInk
import com.haithamassoli.aywabayan.ui.designsystem.Gold
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.countString
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.listening_ayah
import com.haithamassoli.aywabayan.ui.resources.listening_excerpt_range
import com.haithamassoli.aywabayan.ui.resources.listening_excerpt_whole
import com.haithamassoli.aywabayan.ui.resources.listening_minutes_few
import com.haithamassoli.aywabayan.ui.resources.listening_minutes_many
import com.haithamassoli.aywabayan.ui.resources.listening_minutes_one
import com.haithamassoli.aywabayan.ui.resources.listening_minutes_two
import com.haithamassoli.aywabayan.ui.resources.report_ayahs_from_to
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// «تلاوات مختارة»: the rows of the list, and the cards that take the place of the surah dial while one is heard.

/** One selected recitation to a row; the one being heard says so with its moving bars, as a surah in its list. */
internal fun LazyListScope.excerpts(
    found: List<Excerpt>,
    state: ListeningState,
    play: (Excerpt) -> Unit,
) {
    itemsIndexed(found, key = { _, excerpt -> excerpt.id }) { index, excerpt ->
        val selected = excerpt == state.excerpt?.excerpt
        SegmentedListItem(
            selected = selected,
            onClick = { play(excerpt) },
            shapes = ListItemDefaults.segmentedShapes(index, found.size),
            modifier = Modifier.padding(bottom = ListItemDefaults.SegmentedGap),
            leadingContent = {
                SurahArtwork(excerpt.surah, Modifier.size(CoverSize).clip(MaterialTheme.shapes.medium))
            },
            trailingContent = {
                if (selected && state.playing) {
                    Equalizer(MaterialTheme.colorScheme.onPrimaryContainer)
                } else {
                    Icon(painterResource(Res.drawable.ic_study_play), null, Modifier.size(20.dp))
                }
            },
            supportingContent = {
                Text("${excerpt.passage()} · ${minutes(excerpt)}", color = noteColor(selected))
            },
            colors = optionColors(),
        ) {
            VoiceTitle(excerpt.person, excerpt.recording)
        }
    }
}

/** «هود ٢٩–٤٩», «البقرة ٢٥٥», and the surah's name alone for the whole of it. */
@Composable
internal fun Excerpt.passage(): String {
    val info = Surahs.all[surah - 1]
    return if (ayahs == 1..info.ayahCount) info.nameArabic else "${info.nameArabic} ${numbers()}"
}

@Composable
private fun Excerpt.numbers(): String {
    val first = ayahs.first.toArabicIndicDigits()
    if (ayahs.first == ayahs.last) return first
    return stringResource(Res.string.report_ayahs_from_to, first, ayahs.last.toArabicIndicDigits())
}

/** What is recited of the surah named beside it: «الآيات ٢٩–٤٩», «الآية ٢٥٥», «السورة كاملة». */
@Composable
internal fun Excerpt.part(): String =
    when {
        ayahs == 1..Surahs.all[surah - 1].ayahCount -> stringResource(Res.string.listening_excerpt_whole)
        ayahs.first == ayahs.last -> stringResource(Res.string.listening_ayah, numbers())
        else -> stringResource(Res.string.listening_excerpt_range, numbers())
    }

@Composable
private fun minutes(excerpt: Excerpt): String {
    val minutes = ((excerpt.duration + MINUTE / 2) / MINUTE).toInt().coerceAtLeast(1)
    return countString(minutes, minuteWords, minutes.toArabicIndicDigits())
}

private val minuteWords =
    CountForms(
        one = Res.string.listening_minutes_one,
        two = Res.string.listening_minutes_two,
        few = Res.string.listening_minutes_few,
        many = Res.string.listening_minutes_many,
    )

/** The list as a playlist under the controls, the one being heard in the middle, as the surah is on its dial. */
@Composable
internal fun ExcerptDial(
    playing: Excerpt,
    play: (Excerpt) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val index = Excerpts.all.indexOf(playing)
    val list = rememberLazyListState(initialFirstVisibleItemIndex = index)
    DialDetents(list)
    LaunchedEffect(index) { list.animateScrollToItem(index) }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        LazyRow(
            state = list,
            modifier = Modifier.selectableGroup(),
            flingBehavior = rememberSnapFlingBehavior(list),
            horizontalArrangement = Arrangement.spacedBy(CardGap),
            contentPadding = PaddingValues(horizontal = ((maxWidth - CardWidth) / 2).coerceAtLeast(0.dp)),
        ) {
            items(Excerpts.all, key = { it.id }) { excerpt ->
                ExcerptCard(excerpt, current = excerpt == playing) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    play(excerpt)
                }
            }
        }
    }
}

@Composable
private fun ExcerptCard(
    excerpt: Excerpt,
    current: Boolean,
    play: () -> Unit,
) {
    Surface(
        modifier =
            Modifier
                .width(CardWidth)
                .clip(CardShape)
                .selectable(current, role = Role.RadioButton, onClick = play),
        shape = CardShape,
        color = DeepInk.copy(alpha = CARD),
        contentColor = Pearl,
        // Thicker as well as golden: the colour is not the only sign of the one that is heard.
        border = if (current) BorderStroke(2.dp, Gold) else BorderStroke(1.dp, Pearl.copy(alpha = CARD_EDGE)),
    ) {
        Column(
            Modifier.heightIn(min = CardHeight).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            Text(
                excerpt.passage(),
                color = if (current) Gold else Pearl,
                style = with(MaterialTheme.typography) { if (current) titleSmallEmphasized else titleSmall },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                excerpt.person,
                color = Pearl.copy(alpha = NOTE),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private const val MINUTE = 60_000L
private const val CARD = 0.55f
private const val CARD_EDGE = 0.18f
private const val NOTE = 0.88f
private val CoverSize = 48.dp
private val CardWidth = 172.dp
private val CardHeight = 64.dp
private val CardGap = 10.dp
private val CardShape = RoundedCornerShape(20.dp)
