package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutInput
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
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.util.LruMap
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.ui.designsystem.FadingColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyahColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.bookmark
import com.haithamassoli.aywabayan.ui.designsystem.traceSection
import com.haithamassoli.aywabayan.ui.pack.PageLineMasks
import com.haithamassoli.aywabayan.ui.pack.PageOrnaments
import com.haithamassoli.aywabayan.ui.pack.drawLineMask
import com.haithamassoli.aywabayan.ui.similar.MarkedRun
import com.haithamassoli.aywabayan.ui.similar.drawSimilarLine

/*
 * Drawing of one mushaf page, split by area. Text is measured once per page in composition (the `layout…`
 * functions, remembered by MushafPageView) and only drawn per frame (the `draw…` functions), so neither a redraw
 * nor a change of the highlights or bitmaps shapes text again.
 */

/**
 * Measures the one-line texts of the pages and where their ink sits. Shared by all pages of the pager: the
 * [measurer] caches layouts and this class caches ink positions, and the same juz titles, quarter titles and
 * marker numbers recur on many pages. Not thread-safe; used from composition only.
 */
internal class PageTextMeasurer(
    private val measurer: TextMeasurer,
) {
    private val inkCenters = LruMap<TextLayoutInput, Float>(INK_CACHE_SIZE)

    fun measureLine(
        text: String,
        style: TextStyle,
    ): TextLayoutResult =
        measurer.measure(
            text = text,
            style = style,
            overflow = TextOverflow.Clip,
            // rtl-check: allow. No width limit is passed, so the label is never clipped: this only keeps it on one
            // line, and the page places it by its ink.
            softWrap = false,
            maxLines = 1,
            layoutDirection = LayoutDirection.Rtl,
        )

    /**
     * Vertical centre of the ink of the one-line [layout], from its top. Ayah centres the header and footer texts
     * on `Paint.getTextBounds`, the glyph bounds; the line box of a layout is not centred on the ink of Arabic
     * text or Arabic-Indic digits, so the text is drawn once and its inked rows are measured.
     */
    fun inkCenterY(layout: TextLayoutResult): Float =
        inkCenters.getOrPut(layout.layoutInput) { traceSection("rasterInk") { layout.rasterInkCenterY() } }

    private companion object {
        const val INK_CACHE_SIZE = 128
    }
}

/** A measured text placed by its ink, which is how Ayah centres the header and footer texts. */
internal class PlacedText(
    val layout: TextLayoutResult,
    val topLeft: Offset,
)

/** Everything measured for the header and image area of a page. */
internal class PageTexts(
    val juz: PlacedText,
    val surahs: PlacedText?,
    /** The number glyph of every marker, in the order of `MushafPage.markers`. */
    val markerNumbers: List<PlacedText?>,
)

/** Everything measured for the footer row. */
internal class FooterTexts(
    val pageNumber: PlacedText,
    val quarterTitle: PlacedText?,
)

/**
 * Measures the header texts, in [labelFont], and the marker numbers of [page]. [numbersFont] `null` skips the numbers.
 */
internal fun Density.layoutPageTexts(
    measurer: PageTextMeasurer,
    page: ReaderPage,
    geometry: PageGeometry,
    colors: AyahColors,
    numbersFont: FontFamily?,
    labelFont: FontFamily?,
): PageTexts {
    val headerStyle =
        TextStyle(
            color = colors.quranHeaderText,
            fontSize = geometry.headerTextSize.toSp(),
            fontWeight = FontWeight.Bold,
            fontFamily = labelFont,
        )
    val numberStyle =
        numbersFont?.let {
            TextStyle(
                color = colors.quranMarkerText,
                fontSize = geometry.markerHeight.toFloat().toSp(),
                fontFamily = it,
            )
        }
    val markerNumbers =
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
        }
    if (geometry.labelsBeside) return layoutLabelsBeside(measurer, page, geometry, headerStyle, markerNumbers)
    val juz = measurer.measureLine(page.page.juzTitle, headerStyle)
    val surahs = measurer.measureLine(page.surahNames, headerStyle)
    // Both texts share the baseline that centres the ink of the juz title in the row (QuranImageHeader).
    val top = geometry.headerHeight / 2f - measurer.inkCenterY(juz)
    return PageTexts(
        juz = PlacedText(juz, Offset(geometry.headerFooterWidth - juz.size.width.toFloat(), top)),
        surahs = PlacedText(surahs, Offset(0f, top)),
        markerNumbers = markerNumbers,
    )
}

/**
 * The juz and the surah names one under the other in the column beside a facing page, against the page's side of it.
 * A title too long for the column («الإخلاص الفلق الناس» on a narrow phone) is measured again, smaller, to fit: only
 * that title, so the others keep the size of the column. Both rows centre their ink as the juz title does, as the row
 * above a page does: the surah names, new on most pages, are not rasterised for their own ink.
 */
private fun Density.layoutLabelsBeside(
    measurer: PageTextMeasurer,
    page: ReaderPage,
    geometry: PageGeometry,
    style: TextStyle,
    markerNumbers: List<PlacedText?>,
): PageTexts {
    val onRight = geometry.labelsOnRight(page.page.isRight)
    val column = geometry.headerFooterWidth.toFloat()
    var inkCenter: Float? = null

    fun place(
        text: String,
        row: Int,
    ): PlacedText {
        val measured = measurer.measureLine(text, style)
        val scale = if (measured.size.width > column && column > 0f) column / measured.size.width else 1f
        val smaller = style.copy(fontSize = style.fontSize * scale)
        val layout = if (scale < 1f) measurer.measureLine(text, smaller) else measured
        val center = (inkCenter ?: measurer.inkCenterY(measured).also { inkCenter = it }) * scale
        val left = if (onRight) column - layout.size.width else 0f
        return PlacedText(layout, Offset(left, geometry.headerHeight * row + geometry.headerHeight / 2f - center))
    }
    return PageTexts(
        juz = place(page.page.juzTitle, 0),
        surahs = page.surahNames.takeIf { it.isNotEmpty() }?.let { place(it, 1) },
        markerNumbers = markerNumbers,
    )
}

/** Measures the page number and quarter title of the footer frame, in [labelFont]. */
internal fun Density.layoutFooterTexts(
    measurer: PageTextMeasurer,
    page: ReaderPage,
    geometry: PageGeometry,
    colors: AyahColors,
    labelFont: FontFamily?,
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
                color = colors.quranFooterText,
                fontSize = (geometry.footerFrameHeight * relativeSize).toSp(),
                fontWeight = FontWeight.Bold,
                fontFamily = labelFont,
            )
        val layout = measurer.measureLine(text, style)
        val centerX = geometry.footerTextCenterX(offset, isRight)
        return PlacedText(layout, Offset(centerX - layout.size.width / 2f, frameCenterY - measurer.inkCenterY(layout)))
    }

    return FooterTexts(
        // Every page number is new to the ink cache, so each costs a raster. Composing it from the ink of the ten
        // digits, rasterised once, would not be guaranteed to match: with subpixel glyph positioning the faintest
        // edge rows of a glyph depend on where it lands horizontally, so the centre could move by half a pixel.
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
 * What the page draws under single words, over the highlights of their ayahs and under the letters.
 *
 * @param followed the word being recited. @param similar the lines under the words that tell similar ayahs apart.
 */
internal class WordMarks(
    val followed: FollowedBox?,
    val similar: List<MarkedRun>,
)

private fun DrawScope.drawWordMarks(
    marks: WordMarks,
    geometry: PageGeometry,
    colors: AyahColors,
) {
    marks.followed?.let { drawFollowedWord(it, geometry, colors.quranTint.copy(alpha = FOLLOWED_WORD_ALPHA)) }
    val width = geometry.imageWidth
    for (run in marks.similar) {
        val y = geometry.rowTop(run.line) + geometry.rowPitch * SIMILAR_LINE
        drawSimilarLine(run.left * width, run.right * width, y, colors)
    }
}

/**
 * Draws the image area with its top-left corner at the origin, in Ayah's order: highlight rows, ayah markers,
 * surah title frames, then the line images on top.
 *
 * @param highlights the colours behind the ayahs, from [ayahHighlights].
 * @param outlines the rounded shapes of the page that [highlights] fill.
 * @param bookmarkColors the bookmarked ayahs of the page: their marker shows the bookmark badge instead of the number.
 * @param savedMarks the favorites and noted ayahs of the page: their marker shows a star or a note instead, unless
 *   the ayah is also bookmarked.
 */
internal fun DrawScope.drawImageArea(
    page: ReaderPage?,
    texts: PageTexts?,
    masks: PageLineMasks?,
    tajweed: TajweedPicture?,
    ornaments: PageOrnaments?,
    geometry: PageGeometry,
    colors: AyahColors,
    textTint: ColorFilter,
    highlights: FadingColors<AyahKey>,
    outlines: HighlightOutlines?,
    bookmarkColors: Map<AyahKey, BookmarkColor>,
    savedMarks: Map<AyahKey, SavedMark>,
    savedSymbols: SavedSymbols?,
    practice: PracticeInk?,
    practiceColors: PracticeColors,
    words: WordMarks,
) {
    if (page != null) {
        outlines?.run { draw(highlights) }
        drawWordMarks(words, geometry, colors)
        drawMarkers(
            page,
            texts,
            ornaments,
            geometry,
            colors,
            bookmarkColors,
            savedMarks,
            savedSymbols,
            practice,
            practiceColors.strengths,
        )
        ornaments?.chapterHeader?.let { frame ->
            page.page.surahHeaders.forEach {
                drawBitmap(
                    frame,
                    geometry.chapterFrameRect(it),
                    practiceColors.strengths.titles,
                )
            }
        }
    }
    if (masks != null) {
        if (practice == null) {
            drawLines(masks, geometry, textTint, tajweed)
        } else if (page != null) {
            drawPractice(page.page, masks, geometry, textTint, colors, practice, practiceColors)
        }
    }
}

/**
 * Ayah's priority (spec 01 §6): selection, then the bookmark colour, then the topic shading. A favorite or a note,
 * which Ayah does not have, comes after the bookmark: the reader picked the bookmark's colour. What a recitation
 * repeats comes after both, for the same reason.
 */
internal fun ayahHighlights(
    page: ReaderPage?,
    colors: AyahColors,
    showSections: Boolean,
    bookmarkColors: Map<AyahKey, BookmarkColor>,
    savedMarks: Map<AyahKey, SavedMark>,
    tinted: TintedAyahs,
): Map<AyahKey, Color> =
    buildMap {
        val repeatTint = colors.quranSelection.copy(alpha = REPEAT_TINT)
        for (ayah in page?.page?.ayahs.orEmpty()) {
            val bookmark = bookmarkColors[ayah.key]
            val saved = savedMarks[ayah.key]
            when {
                tinted.selected?.contains(ayah.key) == true -> put(ayah.key, colors.quranSelection)
                bookmark != null -> put(ayah.key, colors.bookmark(bookmark).selection)
                saved != null -> put(ayah.key, colors.saved(saved).selection)
                tinted.repeated?.contains(ayah.key) == true -> put(ayah.key, repeatTint)
                showSections && ayah.isShadedSection -> put(ayah.key, colors.quranSection)
            }
        }
    }

/** Light enough for the ayah being heard to stand out of it. */
private const val REPEAT_TINT = 0.45f

/**
 * The ayah-end markers (spec 01 §3.3): the frame and the number, or for a bookmarked ayah the badge frame with
 * the bookmark symbol on top, tinted with the bookmark colour (`*_bookmark_verse_marker`, which equals the icon
 * colour), and no number. A favorite or a noted ayah gets the same badge frame with a star or a note symbol.
 * Without the badge bitmaps (an older pack) such a marker draws plainly. An exercise may hide the markers of its
 * hidden ayahs ([markerOpacity]).
 */
private fun DrawScope.drawMarkers(
    page: ReaderPage,
    texts: PageTexts?,
    ornaments: PageOrnaments?,
    geometry: PageGeometry,
    colors: AyahColors,
    bookmarkColors: Map<AyahKey, BookmarkColor>,
    savedMarks: Map<AyahKey, SavedMark>,
    savedSymbols: SavedSymbols?,
    practice: PracticeInk?,
    strengths: AyahStrengths,
) {
    val badgeFrame = ornaments?.badgeFrame
    val opacity = practice?.markerOpacity(page.page).orEmpty()
    page.page.markers.forEachIndexed { index, marker ->
        val alpha = (opacity[marker.ayah] ?: 1f) * strengths[marker.ayah]
        if (alpha == 0f) return@forEachIndexed
        val rect = geometry.markerRect(marker)
        val bookmark = bookmarkColors[marker.ayah]
        val symbol = ornaments?.bookmarkSymbol?.takeIf { bookmark != null }
        val saved = savedMarks[marker.ayah]?.takeIf { bookmark == null && badgeFrame != null && savedSymbols != null }
        val frame = badgeFrame?.takeIf { symbol != null || saved != null } ?: ornaments?.verseMarker
        frame?.let { drawBitmap(it, rect, alpha) }
        if (symbol != null && bookmark != null) {
            val tint = ColorFilter.tint(colors.bookmark(bookmark).icon, BlendMode.SrcIn)
            drawBitmap(symbol, rect, alpha, tint)
        } else if (saved != null && savedSymbols != null) {
            drawSavedSymbol(savedSymbols.of(saved), rect, colors.saved(saved), alpha)
        } else {
            texts?.markerNumbers?.getOrNull(index)?.let { drawText(it.layout, topLeft = it.topLeft, alpha = alpha) }
        }
    }
}

private fun DrawScope.drawLines(
    masks: PageLineMasks,
    geometry: PageGeometry,
    textTint: ColorFilter,
    tajweed: TajweedPicture?,
) {
    val size = IntSize(geometry.imageWidth, geometry.lineHeight)
    for (line in 1..Mushaf.LINES_PER_PAGE) {
        if (tajweed != null && tajweed.covers(line)) continue
        drawLineMask(masks, line, IntOffset(0, geometry.lineTop(line)), size, textTint)
    }
    tajweed?.draw(this, geometry)
}

/** Draws the header row with its top-left corner at the origin. */
internal fun DrawScope.drawHeader(texts: PageTexts) {
    drawText(texts.juz.layout, topLeft = texts.juz.topLeft)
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
    // The frame whose page-number cell is on the side the footer holds to.
    val frame =
        when {
            page.page.startingQuarter == null -> ornaments?.pageMarker
            geometry.labelsOnRight(isRight) -> ornaments?.quarterMarkerRight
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

private fun DrawScope.drawBitmap(
    image: ImageBitmap,
    rect: IntRect,
    alpha: Float = 1f,
    colorFilter: ColorFilter? = null,
) = drawImage(
    image = image,
    dstOffset = IntOffset(rect.left, rect.top),
    dstSize = IntSize(rect.width, rect.height),
    alpha = alpha,
    colorFilter = colorFilter,
    filterQuality = FilterQuality.Low,
)

/**
 * Vertical centre of the ink of this one-line layout, from its top; the line box centre for blank text. Draws
 * the layout into a bitmap with room above and below the line box (marks may reach outside it) and finds the
 * first and last inked rows, so it measures what the platform's own font fallback and shaping draw.
 */
private fun TextLayoutResult.rasterInkCenterY(): Float {
    val width = size.width
    val height = size.height
    if (width <= 0 || height <= 0) return height / 2f
    val margin = height
    val bitmap = ImageBitmap(width, height + 2 * margin)
    CanvasDrawScope().draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = Canvas(bitmap),
        size = Size(width.toFloat(), bitmap.height.toFloat()),
    ) {
        translate(top = margin.toFloat()) { drawText(this@rasterInkCenterY, color = Color.Black) }
    }
    val pixels = IntArray(width * bitmap.height)
    bitmap.readPixels(pixels)
    val rows = inkedRows(pixels, width) ?: return height / 2f
    return (rows.first + rows.last + 1) / 2f - margin
}

/**
 * The first..last row of the [width]-wide ARGB [pixels] that has any non-transparent pixel; `null` when none.
 *
 * Plain index loops: this scans every pixel of a page number raster in the frame the page enters the pager, and
 * the range and predicate helpers of the standard library would box each index on the way.
 */
internal fun inkedRows(
    pixels: IntArray,
    width: Int,
): IntRange? {
    val rows = pixels.size / width
    var first = 0
    while (first < rows && !isRowInked(pixels, width, first)) first++
    if (first == rows) return null
    var last = rows - 1
    while (!isRowInked(pixels, width, last)) last--
    return first..last
}

private fun isRowInked(
    pixels: IntArray,
    width: Int,
    row: Int,
): Boolean {
    var index = row * width
    val end = index + width
    while (index < end) {
        if (pixels[index] ushr ALPHA_SHIFT != 0) return true
        index++
    }
    return false
}

private const val ALPHA_SHIFT = 24

/** The `quran_numbers.ttf` glyph of an ayah number: `U+E900 + ayah - 1`. */
internal fun markerGlyph(ayah: AyahKey): String = (MARKER_GLYPH_BASE + ayah.ayah - 1).toChar().toString()

private const val MARKER_GLYPH_BASE = 0xE900

/** As in the text mushaf: over the recited ayah's highlight, the letters stay as legible as around them. */
private const val FOLLOWED_WORD_ALPHA = 0.32f

/** How far down its row the line under a word lies: below the letters, above the marks of the next row. */
private const val SIMILAR_LINE = 0.92f
