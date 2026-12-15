package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import com.haithamassoli.aywabayan.ui.resources.listening_speed
import com.haithamassoli.aywabayan.ui.resources.listening_speed_hint
import com.haithamassoli.aywabayan.ui.resources.listening_speed_value
import org.jetbrains.compose.resources.stringResource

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

/** The choice stays open: the voice answers at once, and the reader goes on until it sounds right. */
@Composable
internal fun SpeedChoices(
    selected: Int,
    choose: (Int) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
        ChoiceGrid(recitationSpeeds, selected, columns = SPEED_COLUMNS, choose = {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            choose(it)
        }) { speed -> Text(speedLabel(speed), style = MaterialTheme.typography.titleMediumEmphasized) }
    }
}

/** Three by two keeps «١٫٢٥×» whole on a phone and at large text sizes, where one row of six would break it. */
private const val SPEED_COLUMNS = 3
