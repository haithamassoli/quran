package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.listening.ListeningRepeat
import com.haithamassoli.aywabayan.core.listening.RepeatScope
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.RepeatingStep
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.listening.ChoiceGrid
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.listening.MAX_SPEED
import com.haithamassoli.aywabayan.ui.listening.MIN_SPEED
import com.haithamassoli.aywabayan.ui.listening.USUAL_TIMES
import com.haithamassoli.aywabayan.ui.listening.repeatOf
import com.haithamassoli.aywabayan.ui.listening.repeatTimes
import com.haithamassoli.aywabayan.ui.listening.speedLabel
import com.haithamassoli.aywabayan.ui.listening.steppedSpeed
import com.haithamassoli.aywabayan.ui.listening.surahEnd
import com.haithamassoli.aywabayan.ui.listening.timesLabel
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.listening_speed_faster
import com.haithamassoli.aywabayan.ui.resources.listening_speed_slower
import com.haithamassoli.aywabayan.ui.resources.repeat
import com.haithamassoli.aywabayan.ui.resources.repeat_ayah_heard
import com.haithamassoli.aywabayan.ui.resources.repeat_from
import com.haithamassoli.aywabayan.ui.resources.repeat_page_heard
import com.haithamassoli.aywabayan.ui.resources.repeat_passage_heard
import com.haithamassoli.aywabayan.ui.resources.repeat_says
import com.haithamassoli.aywabayan.ui.resources.repeat_says_endless
import com.haithamassoli.aywabayan.ui.resources.repeat_says_off
import com.haithamassoli.aywabayan.ui.resources.repeat_scope_ayah
import com.haithamassoli.aywabayan.ui.resources.repeat_scope_page
import com.haithamassoli.aywabayan.ui.resources.repeat_scope_passage
import com.haithamassoli.aywabayan.ui.resources.repeat_scope_surah
import com.haithamassoli.aywabayan.ui.resources.repeat_speed
import com.haithamassoli.aywabayan.ui.resources.repeat_stop
import com.haithamassoli.aywabayan.ui.resources.repeat_surah_heard
import com.haithamassoli.aywabayan.ui.resources.repeat_to
import com.haithamassoli.aywabayan.ui.resources.share_next_ayah
import com.haithamassoli.aywabayan.ui.resources.share_previous_ayah
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * What the recitation's bar opens upward out of itself: «التكرار» and, once it needs a place, the speed. Every touch is
 * at work at once, with nothing to confirm; opening it alone changes nothing.
 */
@Composable
internal fun RepeatPanel(listening: ReaderListening) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = listening.panelOpen,
        enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
        exit = shrinkVertically(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
    ) {
        Column {
            BoxWithConstraints(Modifier.heightIn(max = panelRoom()).verticalScroll(rememberScrollState())) {
                PanelContent(listening, wide = maxWidth >= WidePanel)
            }
            HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = AyWaBayanThemeTokens.colors.separator)
        }
    }
}

/** What is left of the window, or of its lower half in the tabletop pose, over the bars at its foot. */
@Composable
private fun panelRoom(): Dp {
    val shape = LocalWindowShape.current
    val chrome = readerChrome(shape)
    val insets =
        with(LocalDensity.current) {
            val top = if (chrome == ReaderChrome.TABLETOP) 0 else WindowInsets.stableStatusBars.getTop(this)
            (top + WindowInsets.stableNavigationBars.getBottom(this)).toDp()
        }
    val window = tabletopSplit(shape)?.let { shape.size.height - it.controlsStart } ?: shape.size.height
    val toolbar =
        when {
            chrome.rails -> 0.dp
            chrome == ReaderChrome.TABLETOP -> (ToolbarHeight + BarGap) * 2
            else -> ToolbarHeight + BarGap
        }
    return (window - insets - toolbar - sessionBarHeight() - FloatingBarMargin * 2).coerceAtLeast(LeastPanel)
}

/** Side by side in a [wide] bar, which a phone on its side has no height for one under the other. */
@Composable
private fun PanelContent(
    listening: ReaderListening,
    wide: Boolean,
) {
    val controller = koinInject<ListeningController>()
    val haptics = LocalHapticFeedback.current
    val state = listening.state
    val repeat = state.repeat
    val page by produceState<ClosedRange<AyahKey>?>(null, listening, listening.page) { value = listening.pageAyahs() }
    val set = { next: ListeningRepeat? ->
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        controller.setRepeat(next)
    }
    val scopes = @Composable {
        ChoiceGrid(
            RepeatScope.entries,
            repeat?.scope,
            columns = RepeatScope.entries.size,
            choose = { scope -> scope?.let { state.repeatOf(it, repeat?.times ?: USUAL_TIMES, page) }?.let(set) },
            minHeight = ChoiceHeight,
        ) { scope -> scope?.let { ChoiceText(stringResource(it.label)) } }
    }
    val counts = @Composable {
        ChoiceGrid(
            ListeningRepeat.counts,
            repeat?.times,
            columns = ListeningRepeat.counts.size,
            choose = { times ->
                if (times != null) set(repeat?.copy(times = times) ?: state.repeatOf(RepeatScope.AYAH, times, page))
            },
            minHeight = ChoiceHeight,
        ) { times -> times?.let { CountText(it) } }
    }
    val passage = @Composable { if (repeat?.scope == RepeatScope.PASSAGE) PassageEnds(repeat, controller) }
    Column(
        Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PanelTitle(on = repeat != null, stop = { set(null) })
        if (wide) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    scopes()
                    passage()
                    RepeatInWords(repeat)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    counts()
                    SpeedRow(state.speed, controller)
                }
            }
        } else {
            scopes()
            passage()
            counts()
            RepeatInWords(repeat)
            HorizontalDivider(color = AyWaBayanThemeTokens.colors.separator)
            SpeedRow(state.speed, controller)
        }
    }
}

@Composable
private fun PanelTitle(
    on: Boolean,
    stop: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(start = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.repeat),
            Modifier.semantics { heading() },
            color = colors.text,
            style = MaterialTheme.typography.titleMediumEmphasized,
        )
        if (on) {
            TextButton(
                stop,
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.textButtonColors(contentColor = colors.tint),
            ) { Text(stringResource(Res.string.repeat_stop), style = MaterialTheme.typography.labelLargeEmphasized) }
        }
    }
}

@Composable
private fun ChoiceText(text: String) =
    Text(text, style = MaterialTheme.typography.labelLargeEmphasized, textAlign = TextAlign.Center)

/** «٣», or ∞ for a repeat without an end; both are said in words. */
@Composable
private fun CountText(times: Int) {
    val spoken = repeatTimes(times)
    Text(
        timesLabel(times),
        Modifier.semantics { contentDescription = spoken },
        style = MaterialTheme.typography.titleMediumEmphasized,
        maxLines = 1,
    )
}

private val RepeatScope.label: StringResource
    get() =
        when (this) {
            RepeatScope.AYAH -> Res.string.repeat_scope_ayah
            RepeatScope.PASSAGE -> Res.string.repeat_scope_passage
            RepeatScope.PAGE -> Res.string.repeat_scope_page
            RepeatScope.SURAH -> Res.string.repeat_scope_surah
        }

/** What will happen, in words. */
@Composable
private fun RepeatInWords(repeat: ListeningRepeat?) {
    val text =
        if (repeat == null) {
            stringResource(Res.string.repeat_says_off)
        } else {
            val heard =
                stringResource(
                    when (repeat.scope) {
                        RepeatScope.AYAH -> Res.string.repeat_ayah_heard
                        RepeatScope.PASSAGE -> Res.string.repeat_passage_heard
                        RepeatScope.PAGE -> Res.string.repeat_page_heard
                        RepeatScope.SURAH -> Res.string.repeat_surah_heard
                    },
                )
            if (repeat.endless) {
                stringResource(Res.string.repeat_says_endless, heard)
            } else {
                stringResource(Res.string.repeat_says, heard, repeatTimes(repeat.times))
            }
        }
    Text(
        text,
        Modifier.padding(horizontal = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
        color = AyWaBayanThemeTokens.colors.text.copy(alpha = 0.76f),
        style = MaterialTheme.typography.bodyMedium,
    )
}

/**
 * «من» and «إلى». The numbers move with the finger, and the voice hears of them once it rests: a held step would
 * otherwise send it to each ayah it passes.
 */
@Composable
private fun PassageEnds(
    repeat: ListeningRepeat,
    controller: ListeningController,
) {
    var ends by remember(repeat.from, repeat.to) { mutableStateOf(repeat.from.ayah..repeat.to.ayah) }
    LaunchedEffect(ends, repeat) {
        val moved = repeat.copy(from = repeat.from.copy(ayah = ends.first), to = repeat.to.copy(ayah = ends.last))
        if (moved == repeat) return@LaunchedEffect
        delay(SETTLE_MS)
        controller.setRepeat(moved)
    }
    val last = repeat.to.surahEnd.ayah
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val each = Modifier.weight(1f)
        PassageEnd(Res.string.repeat_from, ends.first, 1..ends.last, { ends = it..ends.last }, each)
        PassageEnd(Res.string.repeat_to, ends.last, ends.first..last, { ends = ends.first..it }, each)
    }
}

@Composable
private fun PassageEnd(
    label: StringResource,
    ayah: Int,
    range: IntRange,
    change: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = stringResource(label)
    val number = ayah.toArabicIndicDigits()
    // The buttons say which end they move, and where it is.
    val step = Modifier.semantics { stateDescription = "$name $number" }
    // A ground of its own: the − of one end stands right beside the + of the other.
    Row(
        modifier.background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RepeatingStep(
            Res.drawable.ic_remove,
            stringResource(Res.string.share_previous_ayah),
            ayah > range.first,
            step,
        ) {
            change(ayah - 1)
        }
        Text(
            "$name $number",
            Modifier.weight(1f).clearAndSetSemantics {},
            color = AyWaBayanThemeTokens.colors.text,
            style = MaterialTheme.typography.labelLargeEmphasized,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        RepeatingStep(Res.drawable.ic_add, stringResource(Res.string.share_next_ayah), ayah < range.last, step) {
            change(ayah + 1)
        }
    }
}

@Composable
private fun SpeedRow(
    speed: Int,
    controller: ListeningController,
) {
    val colors = AyWaBayanThemeTokens.colors
    val value = speedLabel(speed)
    val said = Modifier.semantics { stateDescription = value }
    Row(Modifier.fillMaxWidth().padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(Res.string.repeat_speed),
            Modifier.weight(1f),
            color = colors.text,
            style = MaterialTheme.typography.titleSmallEmphasized,
        )
        RepeatingStep(
            Res.drawable.ic_remove,
            stringResource(Res.string.listening_speed_slower),
            speed > MIN_SPEED,
            said,
        ) {
            controller.setSpeed(steppedSpeed(speed, -1))
        }
        Text(
            value,
            Modifier.widthIn(min = 64.dp).clearAndSetSemantics {},
            color = colors.text,
            style = MaterialTheme.typography.titleMediumEmphasized,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        RepeatingStep(Res.drawable.ic_add, stringResource(Res.string.listening_speed_faster), speed < MAX_SPEED, said) {
            controller.setSpeed(steppedSpeed(speed, 1))
        }
    }
}

private val ChoiceHeight = 46.dp
private val WidePanel = 520.dp

/** A few choices stay in view, and the rest scrolls, however low the window. */
private val LeastPanel = 120.dp

private const val SETTLE_MS = 350L
