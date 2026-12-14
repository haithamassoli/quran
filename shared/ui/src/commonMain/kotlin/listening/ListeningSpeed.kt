package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.reader.decimalLabel
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listening_speed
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

/** The choice stays open: the voice answers at once, and the reader goes on until it sounds right. */
@Composable
internal fun SpeedChoices(
    selected: Int,
    choose: (Int) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.listening_speed), style = MaterialTheme.typography.titleSmallEmphasized)
        BoxWithConstraints {
            // A narrow sheet or large text gets two rows, instead of breaking the numbers.
            val all = recitationSpeeds.size
            val fits = maxWidth / all >= RoomForSpeed * LocalDensity.current.fontScale
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                recitationSpeeds.chunked(if (fits) all else all / 2).forEach { speeds ->
                    ConnectedChoices(speeds.map { speedLabel(it) }, speeds.indexOf(selected), {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        choose(speeds[it])
                    })
                }
            }
        }
    }
}

/** «١٫٢٥×» and the padding of its button, at the normal text size. */
private val RoomForSpeed = 50.dp
