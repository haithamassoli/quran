// The artwork's proportions are fractions of its side, chosen by eye and shared by the screen and the system image.
@file:Suppress("MagicNumber")

package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.ui.designsystem.Pearl
import com.haithamassoli.aywabayan.ui.designsystem.SurahPalette
import com.haithamassoli.aywabayan.ui.designsystem.fontFromBytes
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.surahPalette
import com.haithamassoli.aywabayan.ui.pack.PackFontCache
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.thmanyah_sans_bold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getFontResourceBytes
import org.jetbrains.compose.resources.getSystemResourceEnvironment
import org.koin.compose.koinInject

/**
 * The side of the cover for the system's media controls, which the widgets scale down. Android scales it down for the
 * notification and up to the width of the quick settings card; the iOS lock screen shows it at most this wide, on the
 * largest iPads.
 */
private const val SYSTEM_ARTWORK_PIXELS = 720

/**
 * How a surah is named on its artwork: the mushaf's calligraphic «سورة …» from the pack's title font, or, without the
 * pack, the plain name in [labelFont], the bold interface face that also writes the surah's number.
 */
internal class ArtworkTitle(
    val text: String,
    val font: FontFamily?,
    val labelFont: FontFamily?,
)

/**
 * The surah's cover, as an album has one: drawn on the listening screen, and as a square image for the system's
 * media controls (the notification, the lock screen, quick settings), where Android 13 and later also take the
 * player's colours from it. Both come from [drawSurahArtwork], so they cannot drift apart.
 *
 * Nothing about the artwork is stored: it is drawn from the surah's number, its palette and the pack's fonts.
 */
internal class SurahArtworks(
    private val mushaf: MushafRepository,
    private val fonts: PackFontCache,
    private val logger: Logger,
) {
    private var glyphs: Map<Int, Int>? = null
    private val images = LinkedHashMap<Int, ImageBitmap>()
    private var labelFont: FontFamily? = null

    /** The title if the pack's font is already loaded, so a screen opened again draws it at once. */
    fun loadedTitle(surah: Int): ArtworkTitle? {
        val glyph = glyphs?.get(surah)
        val font = fonts.loaded(PackFont.QURAN_TITLES)
        val label = labelFont
        if (glyph == null || font == null || label == null) return null
        return ArtworkTitle(glyph.toChar().toString(), font, label)
    }

    suspend fun title(surah: Int): ArtworkTitle {
        loadedTitle(surah)?.let { return it }
        val all =
            glyphs ?: logger.loadOrNull("the surah title glyphs for the artwork") {
                mushaf.surahs().associate { it.number to it.titleCodePoint }
            }
        val glyph = all?.also { glyphs = it }?.get(surah)
        val font =
            glyph?.let {
                logger.loadOrNull("the title font for the artwork") { fonts.family(PackFont.QURAN_TITLES) }
            }
        val label = labelFont ?: loadLabelFont()?.also { labelFont = it }
        return if (glyph != null && font != null) {
            ArtworkTitle(glyph.toChar().toString(), font, label)
        } else {
            ArtworkTitle(Surahs.all[surah - 1].nameArabic, null, label)
        }
    }

    // From its bytes, not with rememberAppFont: the system's media controls ask for the artwork without any screen.
    private suspend fun loadLabelFont(): FontFamily? =
        logger.loadOrNull("the interface font for the artwork") {
            withContext(Dispatchers.Default) {
                val bytes = getFontResourceBytes(getSystemResourceEnvironment(), Res.font.thmanyah_sans_bold)
                fontFromBytes("thmanyah_sans_bold", bytes)
            }
        }

    /**
     * The artwork of [surah] as a square of [SYSTEM_ARTWORK_PIXELS]. The last few are kept: the system asks again on
     * every ayah, and a recitation stays in one surah for many of them.
     */
    suspend fun image(
        surah: Int,
        fonts: FontFamily.Resolver,
    ): ImageBitmap {
        images[surah]?.let { return it }
        val title = title(surah)
        val image =
            withContext(Dispatchers.Default) {
                val density = Density(1f)
                val measurer = TextMeasurer(fonts, density, LayoutDirection.Rtl)
                val side = SYSTEM_ARTWORK_PIXELS
                val canvas = Size(side.toFloat(), side.toFloat())
                val text = measureArtwork(measurer, density, title, surah, canvas.width)
                ImageBitmap(side, side).also { bitmap ->
                    CanvasDrawScope().draw(density, LayoutDirection.Rtl, Canvas(bitmap), canvas) {
                        drawSurahArtwork(surahPalette(surah), text)
                    }
                }
            }
        images[surah] = image
        if (images.size > KEPT_IMAGES) images.remove(images.keys.first())
        return image
    }

    private companion object {
        const val KEPT_IMAGES = 3
    }
}

/** The artwork of [surah] filling this box; the shape that clips it is the caller's. Decoration only. */
@Composable
internal fun SurahArtwork(
    surah: Int,
    modifier: Modifier = Modifier,
) {
    val artworks = koinInject<SurahArtworks>()
    // Keyed by the surah: produceState keeps its last value when its key changes, which would draw the previous
    // surah's title over the new number and colours until the new one loads.
    val title =
        key(surah) {
            produceState(artworks.loadedTitle(surah), surah) { value = artworks.title(surah) }.value
        }
    val measurer = rememberTextMeasurer()
    val palette = surahPalette(surah)
    Spacer(
        modifier.clearAndSetSemantics {}.drawWithCache {
            val text = title?.let { measureArtwork(measurer, this, it, surah, size.minDimension) }
            onDrawBehind { drawSurahArtwork(palette, text) }
        },
    )
}

internal class ArtworkText(
    val title: TextLayoutResult,
    val number: TextLayoutResult,
)

/** The title at the largest size that keeps it inside the medallion, and the surah's number under it. */
private fun measureArtwork(
    measurer: TextMeasurer,
    density: Density,
    title: ArtworkTitle,
    surah: Int,
    side: Float,
): ArtworkText {
    fun sp(px: Float): TextUnit = with(density) { px.toSp() }

    // BasicText rules: a TextMeasurer does not read the theme, so the direction is set here (docs/rtl.md, 7).
    val style =
        TextStyle(
            color = Pearl,
            fontFamily = title.font ?: title.labelFont,
            // The label font is the bold file already: asked for bold again, iOS would thicken it.
            fontWeight = if (title.font == null && title.labelFont == null) FontWeight.Bold else null,
            textAlign = TextAlign.Center,
            textDirection = TextDirection.Content,
        )
    val widest = side * TITLE_WIDTH
    var size = side * if (title.font == null) 0.15f else 0.2f
    var layout = measurer.measure(title.text, style.copy(fontSize = sp(size)), density = density, maxLines = 1)
    if (layout.size.width > widest) {
        size *= widest / layout.size.width
        layout = measurer.measure(title.text, style.copy(fontSize = sp(size)), density = density, maxLines = 1)
    }
    val number =
        measurer.measure(
            surah.toArabicIndicDigits(),
            style.copy(
                fontFamily = title.labelFont,
                fontWeight = if (title.labelFont == null) FontWeight.Bold else null,
                fontSize = sp(side * 0.07f),
                color = Pearl,
            ),
            density = density,
        )
    return ArtworkText(layout, number)
}

/**
 * A medallion in the middle of an eight-pointed rosette, on the palette's light: two squares turned against each
 * other, two smaller ones between them, a ring and a dotted ring. The title sits in the medallion, the middle band
 * of the square, which is what the system keeps when it crops the image to a wide card.
 */
internal fun DrawScope.drawSurahArtwork(
    palette: SurahPalette,
    text: ArtworkText?,
) {
    val side = size.minDimension
    val middle = center
    drawRect(
        Brush.radialGradient(listOf(palette.mid, palette.base), Offset(middle.x, size.height * 0.42f), side * 0.75f),
    )
    val line = Stroke(side * 0.006f)
    val lines = palette.accent.copy(alpha = 0.5f)
    for ((half, angle) in listOf(0.3f to 0f, 0.3f to 45f, 0.21f to 22.5f, 0.21f to 67.5f)) {
        rotate(angle, middle) {
            drawRect(
                lines,
                middle - Offset(side * half, side * half),
                Size(side * half * 2, side * half * 2),
                style = line,
            )
        }
    }
    drawCircle(lines, side * 0.38f, middle, style = line)
    drawCircle(
        lines,
        side * 0.44f,
        middle,
        style =
            Stroke(
                side * 0.008f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(side * 0.006f, side * 0.018f)),
            ),
    )
    drawCircle(lerp(palette.mid, palette.base, 0.55f), side * MEDALLION, middle)
    drawCircle(palette.accent.copy(alpha = 0.7f), side * MEDALLION, middle, style = line)
    if (text == null) return
    drawText(
        text.title,
        topLeft = Offset(middle.x - text.title.size.width / 2f, middle.y - text.title.size.height / 2f),
    )
    drawText(
        text.number,
        color = palette.accent,
        topLeft = Offset(middle.x - text.number.size.width / 2f, size.height * 0.86f - text.number.size.height / 2f),
    )
}

/** The medallion's radius, and the widest the title may be inside it. */
private const val MEDALLION = 0.34f
private const val TITLE_WIDTH = 0.6f
