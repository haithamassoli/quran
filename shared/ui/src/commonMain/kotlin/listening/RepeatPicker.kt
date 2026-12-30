package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.listening.ListeningRepeat
import com.haithamassoli.aywabayan.core.listening.RepeatScope
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.DeepInk
import com.haithamassoli.aywabayan.ui.designsystem.Gold
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.SystemBack
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_done
import com.haithamassoli.aywabayan.ui.resources.listening_ayah
import com.haithamassoli.aywabayan.ui.resources.repeat_count
import com.haithamassoli.aywabayan.ui.resources.repeat_none
import com.haithamassoli.aywabayan.ui.resources.repeat_passage_end
import com.haithamassoli.aywabayan.ui.resources.repeat_passage_start
import com.haithamassoli.aywabayan.ui.resources.repeat_range
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * The passage being chosen in the listening mode, of one surah; nothing is repeated until it is confirmed.
 *
 * @property running what was repeated when the choice began: it may be complete by the time it is confirmed.
 * @property alone it was asked for as one ayah: a page that has only it, or only it in this surah, is something else.
 */
internal data class RepeatDraft(
    val surah: Int,
    val from: Int,
    val to: Int,
    val times: Int,
    val running: ListeningRepeat? = null,
    val alone: Boolean = false,
) {
    val count: Int get() = AyahKey(surah, 1).surahInfo.ayahCount

    fun startingAt(ayah: Int) = copy(from = ayah.coerceIn(1, to))

    fun endingAt(ayah: Int) = copy(to = ayah.coerceIn(from, count))

    /** A touch on [ayah] brings the nearer end to it. */
    fun reaching(ayah: Int) = if (ayah - from < to - ayah) startingAt(ayah) else endingAt(ayah)

    /** One ayah alone goes along with the reader's steps, as in the reader's bar; a passage holds them. */
    private fun repeat() =
        ListeningRepeat(
            if (from == to) RepeatScope.AYAH else RepeatScope.PASSAGE,
            AyahKey(surah, from),
            AyahKey(surah, to),
            times,
        )

    /**
     * What confirming it repeats in [state]: what is repeated already, a whole page too, keeps all but how often. A
     * voice chosen meanwhile, from the car say, may lack a surah of the page.
     */
    fun repeat(state: ListeningState): ListeningRepeat =
        (state.repeat ?: running?.takeIf(state.reciter::recites))
            ?.takeIf { it.within(surah) == from..to && (!alone || it.scope == RepeatScope.AYAH) }
            ?.copy(times = times) ?: repeat()

    fun saved(): List<Int> =
        listOf(surah, from, to, times, if (alone) 1 else 0) +
            running
                ?.run {
                    listOf(
                        scope.ordinal,
                        this.from.surah,
                        this.from.ayah,
                        this.to.surah,
                        this.to.ayah,
                    )
                }.orEmpty()

    companion object {
        /** What is repeated already, as far as it lies in the surah being heard, or the ayahs from the one heard on. */
        fun of(state: ListeningState): RepeatDraft {
            val surah = state.key.surah
            val running = state.repeat?.within(surah)
            val usual = state.repeatOf(RepeatScope.PASSAGE, USUAL_TIMES, page = null)?.within(surah)
            val range = running ?: usual ?: state.key.ayah..state.key.ayah
            return RepeatDraft(surah, range.first, range.last, state.repeat?.times ?: USUAL_TIMES, state.repeat)
        }

        /** Of [ayah] alone, in the surah being heard. */
        fun of(
            state: ListeningState,
            ayah: Int,
        ) = of(state).copy(from = ayah, to = ayah, alone = true)

        /** The draft that [saved] gave these numbers for. */
        fun restored(numbers: List<Int>): RepeatDraft {
            val (surah, from, to, times, alone) = numbers
            val running =
                numbers.drop(DRAFT_NUMBERS).takeIf { it.isNotEmpty() }?.let { (scope, first, start, last, end) ->
                    ListeningRepeat(RepeatScope.entries[scope], AyahKey(first, start), AyahKey(last, end), times)
                }
            return RepeatDraft(surah, from, to, times, running, alone = alone == 1)
        }

        /** Its own numbers, before those of what was repeated. */
        private const val DRAFT_NUMBERS = 5
    }
}

/** Whether the slider of the listening mode is given over to choosing a passage, and which one. */
@Stable
internal class RepeatPicker(
    draft: RepeatDraft?,
) {
    var draft by mutableStateOf(draft)

    /** The screen's own Back, as the system's: out of the choice first, and [leave] the screen from there. */
    fun back(leave: () -> Unit) = if (draft == null) leave() else draft = null

    companion object {
        val Saver =
            Saver<RepeatPicker, List<Int>>(
                save = { picker -> picker.draft?.saved().orEmpty() },
                restore = { saved -> RepeatPicker(saved.takeIf { it.isNotEmpty() }?.let(RepeatDraft::restored)) },
            )
    }
}

@Composable
internal fun rememberRepeatPicker(): RepeatPicker = rememberSaveable(saver = RepeatPicker.Saver) { RepeatPicker(null) }

/** The strip of ayahs in the slider's place: «من ٥٤ إلى ٥٧» over cells between two ends to drag. */
@Composable
internal fun RepeatPassage(
    draft: RepeatDraft,
    heard: AyahKey,
    change: (RepeatDraft) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val move = { next: RepeatDraft ->
        if (next != draft) {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            change(next)
        }
    }
    Column(
        Modifier.widthIn(max = GroupWidth).fillMaxWidth().padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val from = draft.from.toArabicIndicDigits()
            val range =
                if (draft.from == draft.to) {
                    stringResource(Res.string.listening_ayah, from)
                } else {
                    stringResource(Res.string.repeat_range, from, draft.to.toArabicIndicDigits())
                }
            Text(
                // The voice may have gone on to the next surah while the passage was chosen, and the header with it.
                if (heard.surah == draft.surah) range else "${AyahKey(draft.surah, 1).surahInfo.nameArabic} · $range",
                Modifier.weight(1f).semantics { heading() },
                color = Pearl,
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
            Text(
                ayahCount(draft.to - draft.from + 1),
                color = Pearl.copy(alpha = 0.88f),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        AyahStrip(draft, heard.takeIf { it.surah == draft.surah }?.ayah, move)
    }
}

@Composable
private fun AyahStrip(
    draft: RepeatDraft,
    heard: Int?,
    move: (RepeatDraft) -> Unit,
) {
    // It opens with a few ayahs before the passage, so that both ways are in view.
    val list = rememberLazyListState((draft.from - 1 - AYAHS_BEFORE).coerceAtLeast(0))
    BoxWithConstraints(Modifier.fillMaxWidth().height(StripHeight)) {
        // Whole pixels, or the ends would drift off the cells of a long surah.
        val pitch =
            with(LocalDensity.current) { maxOf(CellPitch.roundToPx(), constraints.maxWidth / draft.count) }
        val strip = remember(list, pitch) { Strip(list, pitch, constraints.maxWidth) }
        LazyRow(Modifier.fillMaxWidth(), list) {
            items(draft.count) { index ->
                AyahCell(index + 1, strip.pitch, index + 1 in draft.from..draft.to, index + 1 == heard) {
                    move(draft.reaching(index + 1))
                }
            }
        }
        val current by rememberUpdatedState(draft)
        // The start stands on the line before its ayah, and the end on the one after.
        PassageEnd(strip, stringResource(Res.string.repeat_passage_start), draft.from, 1..draft.to, before = 1) {
            move(current.startingAt(it))
        }
        PassageEnd(
            strip,
            stringResource(Res.string.repeat_passage_end),
            draft.to,
            draft.from..draft.count,
            before = 0,
        ) {
            move(current.endingAt(it))
        }
    }
}

/** Where the lines between the cells are, in pixels from the start of the strip, the right. */
private class Strip(
    val list: LazyListState,
    val pitch: Int,
    val width: Int,
) {
    private val scrolled get() = list.firstVisibleItemIndex * pitch + list.firstVisibleItemScrollOffset

    fun line(index: Int): Int = index * pitch - scrolled

    fun nearestLine(position: Float): Int = ((position + scrolled) / pitch).roundToInt()

    fun shows(index: Int): Boolean = line(index) in -SLACK..width + SLACK

    private companion object {
        const val SLACK = 2
    }
}

@Composable
private fun AyahCell(
    ayah: Int,
    pitch: Int,
    chosen: Boolean,
    heard: Boolean,
    pick: () -> Unit,
) {
    val density = LocalDensity.current
    val label = stringResource(Res.string.listening_ayah, ayah.toArabicIndicDigits())
    val color =
        when {
            chosen && heard -> Gold
            chosen -> Gold.copy(alpha = 0.6f)
            heard -> Pearl.copy(alpha = 0.42f)
            else -> Pearl.copy(alpha = 0.16f)
        }
    Column(
        Modifier
            .width(with(density) { pitch.toDp() })
            .fillMaxHeight()
            .clickable(onClick = pick)
            .semantics {
                contentDescription = label
                selected = chosen
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(HandleHeight).padding(horizontal = 1.5.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth().height(CellHeight).background(color, RoundedCornerShape(6.dp)))
        }
        Text(
            ayah.toArabicIndicDigits(),
            Modifier.clearAndSetSemantics {},
            color = if (chosen) Gold else Pearl.copy(alpha = 0.8f),
            // Three digits fit the cell at every text size.
            fontSize = with(density) { minOf(12.sp.toDp(), 14.dp).toSp() },
            maxLines = 1,
            style = MaterialTheme.typography.run { if (chosen) labelMediumEmphasized else labelMedium },
        )
    }
}

/**
 * One end of the passage, on a line between two cells. Held at an edge of the strip it brings on the ayahs
 * beyond it, faster the longer it is held.
 *
 * @param before how many lines [ayah] is after its own: 1 for the start.
 * @param drag called with the ayah the finger brings it to.
 */
@Composable
private fun BoxScope.PassageEnd(
    strip: Strip,
    label: String,
    ayah: Int,
    range: IntRange,
    before: Int,
    drag: (ayah: Int) -> Unit,
) {
    var held by remember { mutableStateOf(false) }
    var finger by remember { mutableFloatStateOf(0f) }
    val line by rememberUpdatedState(ayah - before)
    val currentDrag by rememberUpdatedState(drag)
    val shown by remember(strip) { derivedStateOf { strip.shows(line) } }
    MovesOnAtEdges(strip, held, { finger }) { currentDrag(strip.nearestLine(finger) + before) }
    if (!shown && !held) return
    val state = stringResource(Res.string.listening_ayah, ayah.toArabicIndicDigits())
    Box(
        Modifier
            .align(Alignment.TopStart)
            .offset { IntOffset(strip.line(line) - HandleTouch.roundToPx() / 2, 0) }
            .size(HandleTouch, HandleHeight)
            .pointerInput(strip) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        finger = strip.line(line).toFloat()
                        held = true
                    },
                    onDragEnd = { held = false },
                    onDragCancel = { held = false },
                ) { change, amount ->
                    change.consume()
                    // The strip runs from the right, as the app does.
                    finger -= amount
                    currentDrag(strip.nearestLine(finger) + before)
                }
            }.semantics {
                contentDescription = label
                stateDescription = state
                val ends = range.first.toFloat()..range.last.toFloat().coerceAtLeast(range.first + 1f)
                val steps = (range.last - range.first - 1).coerceAtLeast(0)
                progressBarRangeInfo = ProgressBarRangeInfo(ayah.toFloat(), ends, steps)
                setProgress { value ->
                    currentDrag(value.roundToInt())
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Cut out of the cells on both sides.
        Box(Modifier.size(12.dp, HandleHeight).background(DeepInk, RoundedCornerShape(6.dp)))
        Box(Modifier.size(6.dp, HandleHeight).background(Pearl, RoundedCornerShape(3.dp)))
    }
}

/** While [held] at an edge of the strip, the ayahs beyond it come in under the [finger]. */
@Composable
private fun MovesOnAtEdges(
    strip: Strip,
    held: Boolean,
    finger: () -> Float,
    moved: () -> Unit,
) {
    val edge = with(LocalDensity.current) { EdgeZone.toPx() }
    val currentFinger by rememberUpdatedState(finger)
    val currentMoved by rememberUpdatedState(moved)
    LaunchedEffect(held, strip) {
        var speed = 0f
        while (held) {
            withFrameNanos {}
            val way =
                when {
                    currentFinger() < edge -> -1
                    currentFinger() > strip.width - edge -> 1
                    else -> 0
                }
            speed = if (way == 0) 0f else (speed + edge * EDGE_GAIN).coerceAtMost(edge)
            if (way != 0) {
                strip.list.dispatchRawDelta(way * speed)
                currentMoved()
            }
        }
    }
}

/** How often, and what confirms the passage or ends the repeat. Back leaves everything as it was. */
@Composable
internal fun RepeatChoices(
    draft: RepeatDraft,
    picker: RepeatPicker,
    controller: ListeningController,
    asked: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    SystemBack { picker.draft = null }
    Column(
        Modifier.widthIn(max = GroupWidth).fillMaxWidth().padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(Res.string.repeat_count),
            color = Pearl.copy(alpha = 0.88f),
            style = MaterialTheme.typography.labelLarge,
        )
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ListeningRepeat.counts.forEach { times ->
                val chosen = times == draft.times
                SceneChoice(
                    timesLabel(times),
                    chosen,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        picker.draft = draft.copy(times = times)
                    },
                    Modifier.weight(1f).semantics {
                        role = Role.RadioButton
                        selected = chosen
                    },
                    spoken = repeatTimes(times),
                )
            }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val stop = {
                controller.setRepeat(null)
                picker.draft = null
            }
            val confirm = {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                controller.setRepeat(draft.repeat(controller.state.value))
                picker.draft = null
                asked()
            }
            SceneChoice(stringResource(Res.string.repeat_none), chosen = false, stop, Modifier.weight(1f))
            SceneChoice(stringResource(Res.string.hifz_done), chosen = true, confirm, Modifier.weight(CONFIRM_SHARE))
        }
    }
}

/** «٣», or ∞ for a repeat without an end. */
internal fun timesLabel(times: Int): String = if (times == ListeningRepeat.ENDLESS) "∞" else times.toArabicIndicDigits()

@Composable
private fun RowScope.SceneChoice(
    text: String,
    chosen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    spoken: String = text,
) {
    Button(
        onClick,
        shapes = ButtonShapes(RoundedCornerShape(20.dp), RoundedCornerShape(12.dp)),
        modifier = modifier.heightIn(min = 52.dp),
        colors = sceneButtonColors(chosen),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
    ) {
        Text(
            text,
            Modifier.semantics { contentDescription = spoken },
            style = MaterialTheme.typography.titleMediumEmphasized,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

private const val AYAHS_BEFORE = 2
private const val CONFIRM_SHARE = 1.7f
private const val EDGE_GAIN = 0.008f
private val EdgeZone = 32.dp
private val CellPitch = 39.dp
private val CellHeight = 24.dp
private val HandleHeight = 52.dp
private val HandleTouch = 44.dp
private val StripHeight = 76.dp
