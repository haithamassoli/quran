package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_auto_scroll
import com.haithamassoli.aywabayan.ui.resources.ic_display
import com.haithamassoli.aywabayan.ui.resources.ic_headphones
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import org.jetbrains.compose.resources.painterResource

/** Interlocking squares behind the miniature, with the same book and accent as the tour header. */
@Composable
internal fun TourOrnament() {
    val colors = AyWaBayanThemeTokens.colors
    Canvas(Modifier.fillMaxSize()) {
        val side = size.minDimension * 0.71f
        val top = center - Offset(side / 2, side / 2)
        repeat(SQUARES) { index ->
            rotate(index * ANGLE_STEP) {
                drawRect(colors.tintHighlight, top, Size(side, side))
            }
        }
        repeat(SQUARES) { index ->
            rotate(index * ANGLE_STEP) {
                drawRect(colors.groupedAccessory, top, Size(side, side), style = Stroke(0.8.dp.toPx()))
            }
        }
    }
}

@Composable
internal fun PageHeading() {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        Modifier.height(54.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Spacer(Modifier.size(54.dp, 1.dp).background(colors.groupedAccessory))
        Spacer(Modifier.size(6.dp).rotate(DIAMOND_ANGLE).background(colors.groupedAccessory))
        Icon(painterResource(Res.drawable.ic_menu_book), null, tint = colors.tint)
        Spacer(Modifier.size(6.dp).rotate(DIAMOND_ANGLE).background(colors.groupedAccessory))
        Spacer(Modifier.size(54.dp, 1.dp).background(colors.groupedAccessory))
    }
}

/** Abstract word groups keep the illustration legible without quoting or rendering a real page. */
@Composable
internal fun SampleLines(hidden: Boolean) {
    val colors = AyWaBayanThemeTokens.colors
    Canvas(Modifier.fillMaxSize()) {
        val ink = if (hidden) colors.separator else colors.text.copy(alpha = 0.38f)
        val thickness = if (hidden) 2.dp.toPx() else 5.dp.toPx()
        val space = size.height / (LINE_COUNT + 1)
        val unit = size.width / 32
        repeat(LINE_COUNT) { line ->
            val y = space * (line + 1)
            var x = size.width
            var word = line
            while (x > unit) {
                val width = minOf(x, unit * (3 + word % LINE_COUNT))
                drawLine(
                    ink,
                    Offset(x, y),
                    Offset(x - width, y),
                    thickness,
                    StrokeCap.Round,
                )
                x -= width + unit
                word += 2
            }
        }
    }
}

@Composable
internal fun PageFooter(bars: Boolean) {
    val colors = AyWaBayanThemeTokens.colors
    if (!bars) {
        Box(Modifier.height(54.dp), contentAlignment = Alignment.Center) {
            Text(1.toArabicIndicDigits(), color = colors.quranHeaderText)
        }
        return
    }
    // The reader's floating toolbar in miniature: the slider, the two small buttons and listening, filled.
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .background(colors.quranBars, CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            Spacer(Modifier.fillMaxWidth().height(4.dp).background(colors.sliderTrack, CircleShape))
            Spacer(Modifier.size(14.dp).background(colors.tint, CircleShape))
        }
        listOf(Res.drawable.ic_auto_scroll, Res.drawable.ic_display).forEach {
            Icon(painterResource(it), null, Modifier.size(16.dp), tint = colors.text)
        }
        Icon(
            painterResource(Res.drawable.ic_headphones),
            null,
            Modifier.background(colors.tint, RoundedCornerShape(8.dp)).padding(5.dp).size(16.dp),
            tint = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

/** A short pulse draws attention to the gesture without keeping an infinite animation alive. */
@Composable
internal fun TouchTarget(
    focused: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val decoration =
        if (focused) {
            val pulse = remember { Animatable(1f) }
            val motion = MaterialTheme.motionScheme
            LaunchedEffect(motion) {
                repeat(2) {
                    pulse.animateTo(PULSE_SCALE, motion.slowSpatialSpec())
                    pulse.animateTo(1f, motion.slowSpatialSpec())
                }
            }
            Modifier
                .graphicsLayer {
                    scaleX = pulse.value
                    scaleY = pulse.value
                }.background(colors.tintHighlight, CircleShape)
                .border(2.dp, colors.tint, CircleShape)
                .padding(8.dp)
        } else {
            Modifier
        }
    Box(
        decoration,
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
internal fun TouchPoint() {
    val tint = AyWaBayanThemeTokens.colors.tint
    Box(
        Modifier.size(28.dp).background(tint.copy(alpha = 0.18f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(Modifier.size(14.dp).background(tint, CircleShape))
    }
}

private const val PULSE_SCALE = 1.12f
private const val SQUARES = 4
private const val ANGLE_STEP = 90f / SQUARES
private const val DIAMOND_ANGLE = 45f
private const val LINE_COUNT = 5
