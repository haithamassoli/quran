package io.github.haithamassoli44.quran.ui.reader

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.Mushaf
import io.github.haithamassoli44.quran.core.toArabicIndicDigits
import io.github.haithamassoli44.quran.ui.pack.PageLineMasks
import io.github.haithamassoli44.quran.ui.pack.PageOrnaments
import io.github.haithamassoli44.quran.ui.theme.AyahColors

/*
 * Drawing of one mushaf page, split by area. Text is measured once per page in `drawWithCache` (the
 * `layout…` functions) and only drawn per frame (the `draw…` functions), so a redraw never shapes text.
 */

/** A measured text placed by its ink, which is how Ayah centres the header and footer texts. */
internal class PlacedText(
    val layout: TextLayoutResult,
    val topLeft: Offset,
)

/** Everything measured for the header and image area of a page. */
internal class PageTexts(
    val juz: PlacedText?,
    val surahs: PlacedText?,
    /** The number glyph of every marker, in the order of `MushafPage.markers`. */
    val markerNumbers: List<PlacedText?>,
)

/** Everything measured for the footer row. */
internal class FooterTexts(
    val pageNumber: PlacedText,
    val quarterTitle: PlacedText?,
)

/** Measures the header texts and the marker numbers of [page]. [numbersFont] `null` skips the numbers. */
internal fun Density.layoutPageTexts(
    measurer: TextMeasurer,
    page: ReaderPage,
    geometry: PageGeometry,
    colors: AyahColors,
    numbersFont: FontFamily?,
): PageTexts {
    val headerStyle =
        TextStyle(
            color = colors.quranHeaderText,
            fontSize = geometry.headerTextSize.toSp(),
            fontWeight = FontWeight.Bold,
        )
    val juz = measurer.measureLine(page.page.juzTitle, headerStyle)
    val surahs = measurer.measureLine(page.surahNames, headerStyle)
    // Both texts share the baseline that centres the ink of the juz title in the row (QuranImageHeader).
    val top = geometry.headerHeight / 2f - juz.inkCenterY()
    val numberStyle =
        numbersFont?.let {
            TextStyle(color = colors.textLegacy, fontSize = geometry.markerHeight.toFloat().toSp(), fontFamily = it)
        }
    return PageTexts(
        juz = PlacedText(juz, Offset(geometry.headerFooterWidth - juz.size.width.toFloat(), top)),
        surahs = PlacedText(surahs, Offset(0f, top)),
        markerNumbers =
            page.page.markers.map { marker ->
                numberStyle?.let { style ->
                    val glyph = measurer.measureLine(markerGlyph(marker.ayah), style)
                    val rect = geometry.markerRect(marker)
                    // Ayah: baseline = mH/2 - (ascent + descent)/2 with a negative ascent.
                    val ascent = glyph.firstBaseline
                    val descent = glyph.size.height - glyph.firstBaseline
                    val baseline = rect.top + geometry.markerHeight / 2f + (ascent - descent) / 2f
                    PlacedText(
                        glyph,
                        Offset(rect.left + (geometry.markerWidth - glyph.size.width) / 2f, baseline - ascent),
                    )
                }
            },
    )
}

/** Measures the page number and quarter title of the footer frame. */
internal fun Density.layoutFooterTexts(
    measurer: TextMeasurer,
    page: ReaderPage,
    geometry: PageGeometry,
    colors: AyahColors,
): FooterTexts {
    val frameCenterY = geometry.headerHeight / 2f
    val isRight = page.page.isRight

    fun place(
        text: String,
        relativeSize: Float,
        offset: Float,
    ): PlacedText {
        val style =
            TextStyle(
                color = colors.textLegacy,
                fontSize = (geometry.footerFrameHeight * relativeSize).toSp(),
                fontWeight = FontWeight.Bold,
            )
        val layout = measurer.measureLine(text, style)
        val centerX = geometry.footerTextCenterX(offset, isRight)
        return PlacedText(layout, Offset(centerX - layout.size.width / 2f, frameCenterY - layout.inkCenterY()))
    }

    return FooterTexts(
        pageNumber =
            place(
                page.page.number.toArabicIndicDigits(),
                PageGeometry.PAGE_NUMBER_SIZE,
                PageGeometry.PAGE_NUMBER_OFFSET,
            ),
        quarterTitle =
            page.page.startingQuarter?.let {
                place(it.title, PageGeometry.QUARTER_TITLE_SIZE, PageGeometry.QUARTER_TITLE_OFFSET)
            },
    )
}

/**
 * Draws the image area with its top-left corner at the origin, in Ayah's order: highlight rows, ayah markers,
 * surah title frames, then the line images on top.
 */
internal fun DrawScope.drawImageArea(
    page: ReaderPage?,
    texts: PageTexts?,
    masks: PageLineMasks?,
    ornaments: PageOrnaments?,
    geometry: PageGeometry,
    colors: AyahColors,
    textTint: ColorFilter,
    showSections: Boolean,
    selectedAyah: AyahKey?,
) {
    if (page != null) {
        drawHighlights(page, geometry, colors, showSections, selectedAyah)
        drawMarkers(page, texts, ornaments?.verseMarker, geometry)
        ornaments?.chapterHeader?.let { frame ->
            page.page.surahHeaders.forEach { drawBitmap(frame, geometry.chapterFrameRect(it)) }
        }
    }
    if (masks != null) drawLines(masks, geometry, textTint)
}

private fun DrawScope.drawHighlights(
    page: ReaderPage,
    geometry: PageGeometry,
    colors: AyahColors,
    showSections: Boolean,
    selectedAyah: AyahKey?,
) {
    for (ayah in page.page.ayahs) {
        val color =
            when {
                ayah.key == selectedAyah -> colors.quranSelection
                showSections && ayah.isShadedSection -> colors.quranSection
                else -> continue
            }
        ayah.segments.forEach { drawRect(color, geometry.segmentRect(it)) }
    }
}

private fun DrawScope.drawMarkers(
    page: ReaderPage,
    texts: PageTexts?,
    frame: ImageBitmap?,
    geometry: PageGeometry,
) {
    page.page.markers.forEachIndexed { index, marker ->
        frame?.let { drawBitmap(it, geometry.markerRect(marker)) }
        texts?.markerNumbers?.getOrNull(index)?.let { drawText(it.layout, topLeft = it.topLeft) }
    }
}

private fun DrawScope.drawLines(
    masks: PageLineMasks,
    geometry: PageGeometry,
    textTint: ColorFilter,
) {
    val size = IntSize(geometry.imageWidth, geometry.lineHeight)
    for (line in 1..Mushaf.LINES_PER_PAGE) {
        val mask = masks[line] ?: continue
        drawImage(
            image = mask,
            dstOffset = IntOffset(0, geometry.lineTop(line)),
            dstSize = size,
            colorFilter = textTint,
            filterQuality = FilterQuality.Low,
        )
    }
}

/** Draws the header row with its top-left corner at the origin. */
internal fun DrawScope.drawHeader(texts: PageTexts) {
    texts.juz?.let { drawText(it.layout, topLeft = it.topLeft) }
    texts.surahs?.let { drawText(it.layout, topLeft = it.topLeft) }
}

/** Draws the footer row (frame, page number, quarter title) with its top-left corner at the origin. */
internal fun DrawScope.drawFooter(
    page: ReaderPage,
    texts: FooterTexts,
    ornaments: PageOrnaments?,
    geometry: PageGeometry,
) {
    val isRight = page.page.isRight
    val frame =
        when {
            page.page.startingQuarter == null -> ornaments?.pageMarker
            isRight -> ornaments?.quarterMarkerRight
            else -> ornaments?.quarterMarkerLeft
        }
    if (frame != null) {
        val rect = geometry.footerFrameRect(frame.width, frame.height, isRight)
        drawImage(
            image = frame,
            dstOffset = IntOffset(rect.left.toInt(), rect.top.toInt()),
            dstSize = IntSize(rect.width.toInt(), rect.height.toInt()),
            filterQuality = FilterQuality.Low,
        )
    }
    drawText(texts.pageNumber.layout, topLeft = texts.pageNumber.topLeft)
    texts.quarterTitle?.let { drawText(it.layout, topLeft = it.topLeft) }
}

/** The tint that turns the black-on-transparent line masks into text of [color]. */
internal fun textTint(color: Color): ColorFilter = ColorFilter.tint(color, BlendMode.SrcIn)

private fun DrawScope.drawRect(
    color: Color,
    rect: IntRect,
) = drawRect(
    color = color,
    topLeft = Offset(rect.left.toFloat(), rect.top.toFloat()),
    size = Size(rect.width.toFloat(), rect.height.toFloat()),
)

private fun DrawScope.drawBitmap(
    image: ImageBitmap,
    rect: IntRect,
) = drawImage(
    image = image,
    dstOffset = IntOffset(rect.left, rect.top),
    dstSize = IntSize(rect.width, rect.height),
    filterQuality = FilterQuality.Low,
)

private fun TextMeasurer.measureLine(
    text: String,
    style: TextStyle,
): TextLayoutResult =
    measure(
        text = text,
        style = style,
        overflow = TextOverflow.Clip,
        softWrap = false,
        maxLines = 1,
        layoutDirection = LayoutDirection.Rtl,
    )

/** Vertical centre of the ink of this one-line layout, from its top; the line box centre for blank text. */
private fun TextLayoutResult.inkCenterY(): Float {
    val ink: Rect = getPathForRange(0, layoutInput.text.length).getBounds()
    return if (ink.isEmpty) size.height / 2f else ink.center.y
}

/** The `quran_numbers.ttf` glyph of an ayah number: `U+E900 + ayah - 1`. */
internal fun markerGlyph(ayah: AyahKey): String = (MARKER_GLYPH_BASE + ayah.ayah - 1).toChar().toString()

private const val MARKER_GLYPH_BASE = 0xE900
