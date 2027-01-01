// The sign's proportions are fractions of its side, chosen by eye as the cover of a surah is.
@file:Suppress("MagicNumber")

package com.haithamassoli.aywabayan.ui.radio

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.haithamassoli.aywabayan.core.radio.RadioSection
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.SurahPalette
import com.haithamassoli.aywabayan.ui.designsystem.surahPalette
import com.haithamassoli.aywabayan.ui.listening.SYSTEM_ARTWORK_PIXELS
import com.haithamassoli.aywabayan.ui.listening.drawArtworkShapes
import com.haithamassoli.aywabayan.ui.study.share.encodeToPng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Each section has a colour of its own among those of the surahs: its card, its programs and their cover. */
internal val RadioSection.palette: SurahPalette
    get() =
        surahPalette(
            when (this) {
                RadioSection.MIX -> 1
                RadioSection.RECITERS -> 2
                RadioSection.TAFSIR -> 3
                RadioSection.SUNNAH -> 12
                RadioSection.ADHKAR -> 4
                RadioSection.FATWAS -> 9
                RadioSection.TABARI -> 8
                RadioSection.CHANNELS -> 7
                RadioSection.VIDEOS -> 10
                RadioSection.TRANSLATIONS -> 6
            },
        )

/** The cover of the programs of [section], filling this box; the shape that clips it is the caller's. Decoration only. */
@Composable
internal fun RadioArtwork(
    section: RadioSection,
    modifier: Modifier = Modifier,
) {
    val palette = section.palette
    Spacer(
        modifier.clearAndSetSemantics {}.drawBehind {
            drawArtworkShapes(palette)
            drawBroadcast(palette)
        },
    )
}

/**
 * The same cover for the system's media controls, as an image and as its PNG. Drawn once as long as the section stays:
 * it names no program, which the controls write beside it.
 */
internal class RadioCover(
    val section: RadioSection,
    val image: ImageBitmap,
    val png: ByteArray,
)

internal suspend fun radioCover(section: RadioSection): RadioCover =
    withContext(Dispatchers.Default) {
        val side = SYSTEM_ARTWORK_PIXELS
        val image = ImageBitmap(side, side)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Rtl, Canvas(image), Size(side.toFloat(), side.toFloat())) {
            drawArtworkShapes(section.palette)
            drawBroadcast(section.palette)
        }
        RadioCover(section, image, image.encodeToPng())
    }

/** A point that sends waves to both sides, the same in either direction of writing. */
private fun DrawScope.drawBroadcast(palette: SurahPalette) {
    val side = size.minDimension
    drawCircle(Pearl, side * 0.045f, center)
    for ((index, radius) in listOf(0.115f, 0.19f).withIndex()) {
        val reach = side * radius
        val stroke = Stroke(side * 0.03f, cap = StrokeCap.Round)
        for (start in listOf(-45f, 135f)) {
            drawArc(
                color = if (index == 0) Pearl else palette.accent,
                startAngle = start,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(center.x - reach, center.y - reach),
                size = Size(reach * 2, reach * 2),
                style = stroke,
            )
        }
    }
}
