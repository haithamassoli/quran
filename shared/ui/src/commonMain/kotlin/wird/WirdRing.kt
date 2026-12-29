package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.ui.designsystem.LargestFirst
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_check
import org.jetbrains.compose.resources.painterResource

/** How much of a portion is read, as a wave that settles into a plain ring once all of it is. */
@Composable
internal fun WirdRing(
    share: Float,
    modifier: Modifier = Modifier,
    stroke: Dp = 14.dp,
) {
    val scheme = MaterialTheme.colorScheme
    val shown by animateFloatAsState(share.coerceIn(0f, 1f), MaterialTheme.motionScheme.slowSpatialSpec())
    val line = with(LocalDensity.current) { Stroke(stroke.toPx(), cap = StrokeCap.Round) }
    CircularWavyProgressIndicator(
        progress = { shown.coerceIn(0f, 1f) },
        // What it shows is said beside it.
        modifier = modifier.clearAndSetSemantics {},
        color = scheme.primary,
        trackColor = scheme.surfaceVariant,
        stroke = line,
        trackStroke = line,
        gapSize = stroke / 2,
        // A still wave: this is not something at work, and the page is left open.
        waveSpeed = 0.dp,
        wavelength = stroke * WAVE_LENGTH,
    )
}

/** The same in the small, around an icon or alone in the strip of the week. */
@Composable
internal fun SmallRing(
    share: Float,
    size: Dp,
    stroke: Dp,
    track: Color = MaterialTheme.colorScheme.surfaceVariant,
    content: @Composable () -> Unit = {},
) {
    val shown by animateFloatAsState(share.coerceIn(0f, 1f), MaterialTheme.motionScheme.slowSpatialSpec())
    Box(Modifier.size(size).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { shown.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.primary,
            trackColor = track,
            strokeWidth = stroke,
            gapSize = 0.dp,
        )
        content()
    }
}

/**
 * What stands in the ring of [stand]: what was read, a check once that is all of it, or what is to be read in place of
 * a zero ([unread]).
 */
@Composable
internal fun StandMark(
    stand: WirdStand,
    icon: Dp,
    text: TextStyle,
    width: Dp,
) {
    val tint = MaterialTheme.colorScheme.primary
    when {
        stand.state == WirdState.DONE -> {
            Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(icon), tint)
        }

        stand.value == 0 -> {
            val turned = if (stand.kind == WirdKind.TAFSIR) Modifier.mirroredInRtl() else Modifier
            Icon(painterResource(stand.kind.icon), null, Modifier.size(icon).then(turned), tint)
        }

        else -> {
            Text(
                stand.value.toArabicIndicDigits(),
                Modifier.widthIn(max = width),
                color = AyWaBayanThemeTokens.colors.text,
                style = text,
                maxLines = 1,
                // The ring does not grow with the text of the system.
                autoSize = LargestFirst(smallest = 8.sp, largest = text.fontSize),
            )
        }
    }
}

/** A day in the strip of the week: a check, how far it went, or a dash where nothing was asked. */
@Composable
internal fun DayMark(stand: WirdStand?) {
    val scheme = MaterialTheme.colorScheme
    when (stand?.state) {
        WirdState.DONE -> {
            FilledMark {
                Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(18.dp), tint = scheme.onPrimary)
            }
        }

        WirdState.OPEN if stand.value > 0 -> {
            FilledMark {}
        }

        WirdState.DUE, WirdState.PART, WirdState.MISSED -> {
            SmallRing(stand.share, MarkSize, 4.dp)
        }

        else -> {
            Box(Modifier.size(MarkSize), contentAlignment = Alignment.Center) {
                Box(Modifier.size(width = 12.dp, height = 4.dp).background(scheme.surfaceVariant, CircleShape))
            }
        }
    }
}

@Composable
private fun FilledMark(content: @Composable () -> Unit) {
    Box(
        Modifier.size(MarkSize).background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** How much of what was asked is there. An open wird asks for nothing, so anything read fills it. */
internal val WirdStand.share: Float
    get() =
        when {
            state == WirdState.DONE -> 1f
            target == 0 -> if (value > 0) 1f else 0f
            else -> value / target.toFloat()
        }

private val MarkSize = 32.dp
private const val WAVE_LENGTH = 3.6f
