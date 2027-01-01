package com.haithamassoli.aywabayan.ui.widgets

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.textDispatcher
import com.haithamassoli.aywabayan.ui.listening.widgetFonts
import com.haithamassoli.aywabayan.ui.pack.PackFontCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.mp.KoinPlatform

/**
 * Draws an ayah for a widget in the mushaf's Hafs font, which belongs to the data pack: a launcher cannot load it,
 * and the iOS extension does not carry the pack. The app is also where the font's marks are known to come out right.
 */
object AyahDrawing {
    /**
     * [ayah] with its number, centred in [width] × [height] pixels at the largest size that fits, but no larger than
     * [largest] pixels. Opaque black on nothing, for the widget to tint in its own theme. `null` without the font,
     * or when even the smallest size does not fit.
     */
    suspend fun draw(
        ayah: DailyAyah,
        width: Int,
        height: Int,
        largest: Int,
    ): ImageBitmap? {
        val koin = KoinPlatform.getKoinOrNull() ?: return null
        return koin.get<Logger>().loadOrNull("the picture of the ayah") {
            val font = koin.get<PackFontCache>().family(PackFont.HAFS)
            withContext(Dispatchers.Default) { font?.let { picture(ayah.numbered(), it, width, height, largest) } }
        }
    }
}

/** The font draws the number as the medallion that ends an ayah; the no-break space keeps it off a line of its own. */
internal fun DailyAyah.numbered(): String = "$text\u00A0${ayah.toArabicIndicDigits()}"

internal suspend fun picture(
    text: String,
    font: FontFamily,
    width: Int,
    height: Int,
    largest: Int,
): ImageBitmap? {
    val density = Density(1f)
    // The marks and tails of the outer letters reach past the width they are measured by.
    val margin = width / MARGIN
    val room = width - 2 * margin
    val measurer = TextMeasurer(widgetFonts(), density, LayoutDirection.Rtl)

    // BasicText rules: a TextMeasurer does not read the theme, so the direction is set here (docs/internals/rtl.md, 7).
    // Each size asks for the thread anew: where that is the main one, frames come between them.
    suspend fun layout(size: Int): TextLayoutResult =
        withContext(textDispatcher) {
            measurer.measure(
                text,
                TextStyle(
                    color = Color.Black,
                    fontSize = size.sp,
                    lineHeight = (size * LINE_HEIGHT).sp,
                    fontFamily = font,
                    textAlign = TextAlign.Center,
                    textDirection = TextDirection.Content,
                ),
                constraints = Constraints.fixedWidth(room),
            )
        }

    suspend fun fits(size: Int): Boolean =
        layout(size).let { it.size.height <= height && it.multiParagraph.minIntrinsicWidth <= room }

    var small = SMALLEST
    var large = maxOf(largest, SMALLEST)
    if (!fits(small)) return null
    while (small < large) {
        val middle = (small + large + 1) / 2
        if (fits(middle)) small = middle else large = middle - 1
    }
    val result = layout(small)
    return ImageBitmap(width, height).also { bitmap ->
        val size = Size(width.toFloat(), height.toFloat())
        withContext(textDispatcher) {
            CanvasDrawScope().draw(density, LayoutDirection.Rtl, Canvas(bitmap), size) {
                drawText(result, topLeft = Offset(margin.toFloat(), (height - result.size.height) / 2f))
            }
        }
    }
}

private const val SMALLEST = 8

/** The part of the width left free at each side. */
private const val MARGIN = 50

/** Tighter than the app's own ayahs (2), so a long one stays large; the font's highest marks still clear the line. */
private const val LINE_HEIGHT = 1.75f
