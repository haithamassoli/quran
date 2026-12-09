package io.github.haithamassoli44.quran.ui.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The 32 dp circle in front of the index rows of the Ayah app (`NumberCircleView`): a disc in [fill], a pie
 * wedge in [arcColor] covering [arcFraction] of it clockwise from twelve o'clock, then the optional [label].
 *
 * The wedge is how Ayah shows how far into a hizb a quarter row is, so the same badge serves surah rows (a
 * number, no wedge) and quarter rows (a hizb number or a ¼, ½, ¾ wedge).
 */
@Composable
internal fun NumberBadge(
    label: String?,
    fill: Color,
    labelColor: Color,
    modifier: Modifier = Modifier,
    arcColor: Color = Color.Transparent,
    arcFraction: Float = 0f,
) {
    Box(modifier = modifier.size(32.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(color = fill)
            if (arcFraction > 0f) {
                drawArc(color = arcColor, startAngle = -90f, sweepAngle = 360f * arcFraction, useCenter = true)
            }
        }
        if (label != null) {
            Text(text = label, color = labelColor, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
