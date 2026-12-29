package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.ReadingWidth
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_ring
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_hifz
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * How much of today's portion is done, the sign of «حفظي» while that is nothing: a zero in this font is a small dot. A
 * plan that hides its counts keeps the ring alone.
 */
@Composable
internal fun PortionRing(
    done: Int,
    total: Int,
    quiet: Boolean,
    size: Dp = 88.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    track: Color = MaterialTheme.colorScheme.primary.copy(alpha = TRACK_ALPHA),
) {
    val said = stringResource(Res.string.hifz_ring, done.toArabicIndicDigits(), total.toArabicIndicDigits())
    val share by animateFloatAsState(
        if (total == 0) 0f else done.toFloat() / total,
        MaterialTheme.motionScheme.slowSpatialSpec(),
    )
    Box(
        Modifier.size(size).clearAndSetSemantics { if (!quiet) contentDescription = said },
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            progress = { share.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxSize(),
            color = color,
            trackColor = track,
            strokeWidth = size / RING_PARTS,
            gapSize = 0.dp,
        )
        if (done == total && total > 0) {
            Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(size * CHECK_SHARE), tint = color)
        } else if (done == 0 && !quiet) {
            Icon(painterResource(Res.drawable.ic_hifz), null, Modifier.size(size * SIGN_SHARE), tint = color)
        } else if (!quiet) {
            val style =
                if (size >= 60.dp) {
                    MaterialTheme.typography.titleLargeEmphasized
                } else {
                    MaterialTheme.typography.labelMediumEmphasized
                }
            // The ring does not grow with the text of the system, so the numbers shrink to stay inside it.
            Text(
                "${done.toArabicIndicDigits()}/${total.toArabicIndicDigits()}",
                Modifier.width(size * COUNT_SHARE),
                color = color,
                style = style,
                textAlign = TextAlign.Center,
                // rtl-check: allow. Digits alone, which shrink instead of being cut; wrapping would break at the slash.
                softWrap = false,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize),
            )
        }
    }
}

internal val HifzWidth = ReadingWidth

internal val GridGap = 6.dp
private const val TRACK_ALPHA = 0.2f
private const val RING_PARTS = 10
private const val COUNT_SHARE = 0.62f
private const val CHECK_SHARE = 0.33f
private const val SIGN_SHARE = 0.4f
