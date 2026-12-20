package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.ui.designsystem.DeepInk
import com.haithamassoli.aywabayan.ui.designsystem.Gold
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.decimalLabel
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.listening_speed
import com.haithamassoli.aywabayan.ui.resources.listening_speed_faster
import com.haithamassoli.aywabayan.ui.resources.listening_speed_hint
import com.haithamassoli.aywabayan.ui.resources.listening_speed_slower
import com.haithamassoli.aywabayan.ui.resources.listening_speed_value
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** The speed as the reader reads it: «١٫٢٥×». */
@Composable
internal fun speedLabel(percent: Int): String =
    stringResource(Res.string.listening_speed_value, decimalLabel(percent / NORMAL_SPEED.toDouble()))

/** The speed in place of an icon. The button around it has a fixed size, so large text grows only up to [limit]. */
@Composable
internal fun SpeedText(
    percent: Int,
    size: TextUnit = 14.sp,
    limit: Dp = 14.dp,
) {
    val fitting = with(LocalDensity.current) { minOf(size.toDp(), limit).toSp() }
    Text(
        speedLabel(percent),
        // The button says it, as the state of what it opens.
        Modifier.clearAndSetSemantics {},
        fontSize = fitting,
        overflow = TextOverflow.Visible,
        maxLines = 1,
        style = MaterialTheme.typography.labelLargeEmphasized,
    )
}

/** The speed on the reciter card: golden when it is not the recorded pace. */
@Composable
internal fun SpeedPill(
    speed: String,
    golden: Boolean,
    pane: Color,
) {
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .background(if (golden) Gold else pane, RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            speed,
            color = if (golden) DeepInk else Pearl,
            style = MaterialTheme.typography.labelLargeEmphasized,
            maxLines = 1,
        )
    }
}

/**
 * The speed as one number between − and +, a slider under it for a long way, and the usual paces one tap away. The
 * sheet stays open: the voice answers at once, and the reader goes on until it sounds right. Slower is at the start
 * of the row, the right, as it is on the slider.
 *
 * @param compact the smaller buttons and number of a phone on its side, where the speed shares the sheet's height
 *   with nothing but its title and has half its width.
 */
@Composable
internal fun SpeedChoices(
    selected: Int,
    choose: (percent: Int, keep: Boolean) -> Unit,
    compact: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    val tap = { percent: Int ->
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        choose(percent, true)
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.listening_speed),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmallEmphasized,
            )
            // At the far side of the row; it wraps beside the title instead of pushing it out.
            Text(
                stringResource(Res.string.listening_speed_hint),
                Modifier.weight(1f).padding(start = 12.dp),
                color = AyWaBayanThemeTokens.colors.secondaryText,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Left,
            )
        }
        val value = speedLabel(selected)
        Row(verticalAlignment = Alignment.CenterVertically) {
            SpeedStep(
                Res.drawable.ic_remove,
                Res.string.listening_speed_slower,
                value,
                enabled = selected > MIN_SPEED,
                compact = compact,
            ) {
                tap(steppedSpeed(selected, -1))
            }
            // The slider below and the buttons beside it say the same to a screen reader.
            Text(
                value,
                Modifier.weight(1f).clearAndSetSemantics {},
                style =
                    if (compact) {
                        MaterialTheme.typography.headlineMediumEmphasized
                    } else {
                        MaterialTheme.typography.displaySmallEmphasized
                    },
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            SpeedStep(
                Res.drawable.ic_add,
                Res.string.listening_speed_faster,
                value,
                enabled = selected < MAX_SPEED,
                compact = compact,
            ) {
                tap(steppedSpeed(selected, 1))
            }
        }
        SpeedSlider(selected, choose)
        ChoiceGrid(quickSpeeds, selected, columns = quickSpeeds.size, choose = tap) { speed ->
            Text(speedLabel(speed), style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1)
        }
    }
}

/**
 * «أبطأ» or «أسرع», with the speed as its state: a screen reader that presses it again and again stays on the button,
 * and hears the speed it reached there.
 */
@Composable
private fun SpeedStep(
    icon: DrawableResource,
    label: StringResource,
    speed: String,
    enabled: Boolean,
    compact: Boolean,
    click: () -> Unit,
) {
    val wide = IconButtonDefaults.IconButtonWidthOption.Wide
    FilledTonalIconButton(
        onClick = click,
        modifier =
            Modifier
                .size(
                    if (compact) {
                        IconButtonDefaults.smallContainerSize(wide)
                    } else {
                        IconButtonDefaults.mediumContainerSize(wide)
                    },
                ).semantics { stateDescription = speed },
        enabled = enabled,
        shapes = IconButtonDefaults.shapes(),
    ) {
        val iconSize = if (compact) IconButtonDefaults.smallIconSize else IconButtonDefaults.mediumIconSize
        Icon(painterResource(icon), stringResource(label), Modifier.size(iconSize))
    }
}

/**
 * Every step from ٠٫٥× to ٣× under one thumb. Each step is heard while the thumb moves, and kept once it is let go.
 * Fifty ticks would only make a grey line, so the track draws none; its stop marks the far end.
 */
@Composable
private fun SpeedSlider(
    selected: Int,
    choose: (percent: Int, keep: Boolean) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val steps = (MAX_SPEED - MIN_SPEED) / SPEED_STEP - 1
    val slider = remember { SliderState(selected.toFloat(), steps, MIN_SPEED.toFloat()..MAX_SPEED.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(selected) { if (!dragging) slider.value = selected.toFloat() }
    val label = stringResource(Res.string.listening_speed)
    val value = speedLabel(selected)
    Slider(
        state = slider,
        onValueChange = { at: Float ->
            val percent = at.roundToInt()
            dragging = true
            slider.value = percent.toFloat()
            if (percent != selected) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                choose(percent, false)
            }
        },
        onValueChangeFinished = {
            dragging = false
            choose(slider.value.roundToInt(), true)
        },
        modifier =
            Modifier.fillMaxWidth().semantics {
                contentDescription = label
                stateDescription = value
            },
        track = { SliderDefaults.Track(sliderState = it, drawTick = { _, _ -> }) },
    )
}
