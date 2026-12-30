package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.ui.designsystem.LargestFirst
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_check
import org.jetbrains.compose.resources.painterResource

/** How much of a portion is read, around an icon, a number or alone. */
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
            Icon(painterResource(stand.kind.icon), null, Modifier.size(icon), tint)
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

/** How much of what was asked is there. An open wird asks for nothing, so anything read fills it. */
internal val WirdStand.share: Float
    get() =
        when {
            state == WirdState.DONE -> 1f
            target == 0 -> if (value > 0) 1f else 0f
            else -> value / target.toFloat()
        }
