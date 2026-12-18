package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntRect
import com.haithamassoli.aywabayan.core.mushaf.AyahMarker
import com.haithamassoli.aywabayan.core.mushaf.AyahSegment
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.mushaf.SurahHeaderFrame
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.roundToInt

/**
 * Where everything of a mushaf page goes, in pixels, reproducing the Ayah app's integer arithmetic
 * (`ayahapp-re/specs/01-mushaf-page.md` §1–§5) so the page lands on the same pixels as in that app.
 *
 * Three areas are stacked vertically: the header row (juz and surah names), the image area (the 15 line
 * images and the accessories under them) and the footer row (page-number frame). Positions of the header and
 * image area are in *content* coordinates; the content scrolls in landscape ([scrolls]) while the footer stays
 * fixed at [footerTop] of the viewport. In portrait content and viewport coincide.
 *
 * A facing page of a phone on its side ([facing]) has no rows above and below the image area: the 15 lines fill the
 * height, and the header and footer stand in the outer margin beside them ([labelsBeside]), as in a printed mushaf.
 *
 * Inside the image area, coordinates are relative to its top-left corner and 1-based line numbers are used,
 * like the data. Two pitches exist on purpose: the line images are placed with the fractional [linePitch],
 * the accessories (markers, highlight rows, frames) and the hit test with the integer [rowPitch], exactly like
 * Ayah. The difference drifts up to 7 px by line 15 and is part of the look.
 */
@Immutable
internal data class PageGeometry(
    val viewportWidth: Int,
    val viewportHeight: Int,
    val imageWidth: Int,
    val imageHeight: Int,
    val headerHeight: Int,
    /** Width of the header and footer rows; they are inset from the full-bleed image area. */
    val headerFooterWidth: Int,
    val headerTop: Int,
    val imageTop: Int,
    /** Top of the footer row, in viewport coordinates. */
    val footerTop: Int,
    /** Height of the content that holds the header and image area. */
    val contentHeight: Int,
    /** The content is taller than the viewport and scrolls vertically (landscape). */
    val scrolls: Boolean,
    val imageLeft: Int = (viewportWidth - imageWidth) / 2,
    val headerFooterLeft: Int = (viewportWidth - headerFooterWidth) / 2,
    /**
     * The header and the footer are a column in the margin beside the image area, not rows above and below it: the
     * juz and the surah names one under the other at [headerTop], the footer at [footerTop], each [headerHeight]
     * high and against the page's side of the column ([labelsOnRight]).
     */
    val labelsBeside: Boolean = false,
) {
    /**
     * The side of the header and footer rows their texts and the footer frame hold to. In a row above and below the
     * page it is the page's outer edge, the right one of a right-hand page. In a column beside a facing page it is the
     * side of the page itself, the left one of a right-hand page: the labels stay with their page, far from the
     * window's edge and its cutout.
     */
    fun labelsOnRight(isRightPage: Boolean): Boolean = isRightPage != labelsBeside

    /**
     * How wide the text of a full line runs, inset from the line image like the header row above a page. The tajweed
     * glyphs are sized from it; a page whose header stands beside it ([labelsBeside]) keeps the same measure.
     */
    val lineTextWidth: Int get() = headerFooterWidth(imageWidth)

    /** Height of a line image: the 1440×232 source scaled to the image width. */
    val lineHeight: Int get() = imageWidth * LINE_HEIGHT / LINE_WIDTH

    /** Distance between the tops of two line images; lines overlap because [lineHeight] is larger. */
    val linePitch: Float get() = (imageHeight - lineHeight) / (Mushaf.LINES_PER_PAGE - 1).toFloat()

    /** The integer pitch of the accessory rows. */
    val rowPitch: Int get() = (imageHeight - lineHeight) / (Mushaf.LINES_PER_PAGE - 1)

    /** Top of the line image of 1-based [line]. */
    fun lineTop(line: Int): Int = floor(linePitch * (line - 1)).toInt()

    /** Top of the highlight row of 1-based [line]; rows of height [rowPitch] tile the page without gaps. */
    fun rowTop(line: Int): Int = rowPitch * (line - 1) + (lineHeight - rowPitch) / 2

    /** The 1-based line whose highlight row contains [y], or `null` above the first or below the last row. */
    fun lineAt(y: Float): Int? {
        val top = rowTop(1)
        if (y < top) return null
        val line = ((y - top) / rowPitch).toInt() + 1
        return line.takeIf { it <= Mushaf.LINES_PER_PAGE }
    }

    /**
     * Highlight row of one ayah segment, with no gap to the next row as in Ayah. [HighlightOutlines] joins the rows
     * of an ayah and rounds the corners of their outline.
     */
    fun segmentRect(segment: AyahSegment): IntRect {
        val left = (segment.left * imageWidth).toInt()
        val width = ceil((segment.right - segment.left) * imageWidth).toInt()
        val top = rowTop(segment.line)
        return IntRect(left, top, left + width, top + rowPitch)
    }

    val markerWidth: Int get() = (imageWidth * MARKER_WIDTH_FRACTION).toInt()

    /** The marker frame is 180×240, so the height follows the width. */
    val markerHeight: Int get() = MARKER_SOURCE_HEIGHT * markerWidth / MARKER_SOURCE_WIDTH

    /**
     * Frame of an end-of-ayah marker. Its centre is relative to the line image, its row uses [rowPitch].
     * The bounds are rounded like Android's `RectF.round()`; that lands the frames on the screenshot's pixels.
     */
    fun markerRect(marker: AyahMarker): IntRect {
        val left = (marker.centerX * imageWidth - markerWidth / 2).roundToInt()
        val top = (marker.centerY * lineHeight + rowPitch * (marker.line - 1) - markerHeight / 2).roundToInt()
        return IntRect(left, top, left + markerWidth, top + markerHeight)
    }

    /**
     * Where a tap reaches the marker: its frame ([markerRect]) grown around its centre to [touchSize] px each way,
     * the size of a finger, but kept inside its own highlight row and the image area, so it never reaches the lines
     * above and below or the page's margin. The frame itself is about 20 dp wide on a phone, too small to hit. The
     * words next to it still win where the two meet ([markerTapAt]); the frame never shrinks.
     */
    fun markerTouchRect(
        marker: AyahMarker,
        touchSize: Int,
    ): IntRect {
        val frame = markerRect(marker)
        val rowTop = rowTop(marker.line)
        val centerX = (frame.left + frame.right) / 2
        val centerY = (frame.top + frame.bottom) / 2
        val half = touchSize / 2
        return IntRect(
            left = minOf(frame.left, maxOf(centerX - half, 0)),
            top = minOf(frame.top, maxOf(centerY - half, rowTop)),
            right = maxOf(frame.right, minOf(centerX + touchSize - half, imageWidth)),
            bottom = maxOf(frame.bottom, minOf(centerY + touchSize - half, rowTop + rowPitch)),
        )
    }

    val chapterFrameWidth: Int get() = imageWidth * CHAPTER_FRAME_WIDTH / LINE_WIDTH
    val chapterFrameHeight: Int get() = CHAPTER_SOURCE_HEIGHT * chapterFrameWidth / CHAPTER_SOURCE_WIDTH

    /** Ornamental frame drawn under a surah title line. */
    fun chapterFrameRect(frame: SurahHeaderFrame): IntRect {
        val left = (0.5f * imageWidth - chapterFrameWidth / 2).roundToInt()
        val top = (frame.centerY * lineHeight + rowPitch * (frame.line - 1) - chapterFrameHeight / 2).roundToInt()
        return IntRect(left, top, left + chapterFrameWidth, top + chapterFrameHeight)
    }

    /** Font size of the header texts, in px. */
    val headerTextSize: Float get() = headerHeight * (if (headerHeight >= SMALL_ROW) 0.58f else 0.66f)

    /** Height of the footer frame bitmap, in px. */
    val footerFrameHeight: Float get() = headerHeight * (if (headerHeight >= SMALL_ROW) 0.88f else 1f)

    /**
     * The footer frame of a bitmap of [sourceWidth]×[sourceHeight], relative to the footer row. It sits on the
     * outer edge of the page: the right edge of a right-hand page, the left edge of a left-hand one.
     */
    fun footerFrameRect(
        sourceWidth: Int,
        sourceHeight: Int,
        isRightPage: Boolean,
    ): Rect {
        val height = footerFrameHeight
        val width = sourceWidth * height / sourceHeight
        val left = if (labelsOnRight(isRightPage)) headerFooterWidth - width else 0f
        val top = headerHeight / 2f - height / 2f
        return Rect(left, top, left + width, top + height)
    }

    /**
     * Horizontal centre of a footer text, relative to the footer row, for a text whose centre is [offset]
     * (in units of a 114 px-high frame) away from the anchored edge of the frame.
     */
    fun footerTextCenterX(
        offset: Float,
        isRightPage: Boolean,
    ): Float {
        val distance = offset * footerFrameHeight / FOOTER_UNIT
        return if (labelsOnRight(isRightPage)) headerFooterWidth - distance else distance
    }

    companion object {
        private const val LINE_WIDTH = 1080
        private const val LINE_HEIGHT = 174
        private const val MARKER_WIDTH_FRACTION = 0.05f
        private const val MARKER_SOURCE_WIDTH = 180
        private const val MARKER_SOURCE_HEIGHT = 240
        private const val CHAPTER_FRAME_WIDTH = 1038
        private const val CHAPTER_SOURCE_WIDTH = 3420
        private const val CHAPTER_SOURCE_HEIGHT = 384
        private const val SMALL_ROW = 22
        private const val FOOTER_UNIT = 114f

        /** Centre of the page number in the footer frame, in units of a 114 px-high frame. */
        const val PAGE_NUMBER_OFFSET: Float = 138.5f

        /** Centre of the quarter title in the wide cell of the quarter frame. */
        const val QUARTER_TITLE_OFFSET: Float = 425f

        /** Page-number text size relative to [footerFrameHeight]. */
        const val PAGE_NUMBER_SIZE: Float = 0.574f

        /** Quarter-title text size relative to [footerFrameHeight]. */
        const val QUARTER_TITLE_SIZE: Float = 0.472f

        /**
         * The geometry for a viewport of [width]×[height] px: [landscape] when it is wider than tall,
         * else [portrait]. [density] is px per dp.
         */
        fun of(
            width: Int,
            height: Int,
            density: Float,
        ): PageGeometry = if (width > height) landscape(width, height, density) else portrait(width, height)

        /**
         * Portrait (`H8/e.java`): the page fills the width (capped so that the page is at most 1.6 times as tall
         * as wide), header, image area and footer are centred vertically as one block.
         */
        fun portrait(
            width: Int,
            height: Int,
        ): PageGeometry {
            val pad = (height * 0.03f).toInt()
            val available = height - 2 * pad
            val imageWidth = minOf(width, floor(available * 0.625f).toInt())
            var imageHeight = available
            var headerHeight = pad
            val ideal = round(imageWidth / 0.54347825f).toInt()
            if (available > ideal) {
                headerHeight = round((2 * pad + ideal) * 0.03f).toInt()
                imageHeight = ideal
            }
            val top = (height - headerHeight - imageHeight - headerHeight) / 2
            return PageGeometry(
                viewportWidth = width,
                viewportHeight = height,
                imageWidth = imageWidth,
                imageHeight = imageHeight,
                headerHeight = headerHeight,
                headerFooterWidth = headerFooterWidth(imageWidth),
                headerTop = top,
                imageTop = top + headerHeight,
                footerTop = top + headerHeight + imageHeight,
                contentHeight = height,
                scrolls = false,
            )
        }

        /**
         * Landscape (`QuranPageViewGroup`, `D/C0061d.java`): the page is nearly as wide as the screen, so header
         * and image area scroll vertically; the footer stays at the bottom of the viewport.
         */
        fun landscape(
            width: Int,
            height: Int,
            density: Float,
        ): PageGeometry {
            val imageWidth = minOf((LINE_WIDTH * density).toInt(), round(width * 0.97f).toInt())
            val imageHeight = ceil(1.76f * imageWidth).toInt()
            val headerHeight = (0.04f * imageWidth).toInt()
            val headerTop = (0.5f * headerHeight).toInt()
            val imageTop = headerTop + headerHeight
            val bottomMargin = (0.5f * headerHeight).toInt() + headerHeight
            return PageGeometry(
                viewportWidth = width,
                viewportHeight = height,
                imageWidth = imageWidth,
                imageHeight = imageHeight,
                headerHeight = headerHeight,
                headerFooterWidth = headerFooterWidth(imageWidth),
                headerTop = headerTop,
                imageTop = imageTop,
                footerTop = height - (1.5f * headerHeight).toInt(),
                contentHeight = imageTop + imageHeight + bottomMargin,
                scrolls = true,
            )
        }

        /**
         * One of two facing pages on a phone on its side, in a viewport that runs from the window's edge to the spine
         * ([isRightPage]: the right half). The image area is sized as in [portrait] for the whole height and stands
         * [gutter] px from the spine; the header and the footer move to the margin between it and the window's edge,
         * kept [outerMargin] px from that edge (a notch or a Dynamic Island). The page narrows when the margin would
         * hold less than [MIN_LABEL_SHARE] of its width.
         */
        fun facing(
            width: Int,
            height: Int,
            isRightPage: Boolean,
            gutter: Int,
            outerMargin: Int,
        ): PageGeometry {
            val pad = (height * FACING_PAD).toInt()
            val available = height - 2 * pad
            val natural = floor(available * 0.625f).toInt()
            val room = floor((width - gutter - outerMargin) / (1 + MIN_LABEL_SHARE + LABEL_GAP)).toInt()
            val imageWidth = minOf(natural, room).coerceAtLeast(0)
            val imageHeight = minOf(available, round(imageWidth / 0.54347825f).toInt())
            val imageTop = (height - imageHeight) / 2
            val imageLeft = if (isRightPage) gutter else width - gutter - imageWidth
            val labelGap = (imageWidth * LABEL_GAP).toInt()
            val labelsWidth = (width - gutter - imageWidth - labelGap - outerMargin).coerceAtLeast(0)
            // The widest footer, a quarter's frame, must fit the column; the labels shrink with it on a narrow one.
            val headerHeight = minOf((imageWidth * LABEL_ROW).toInt(), (labelsWidth / WIDEST_FOOTER).toInt())
            return PageGeometry(
                viewportWidth = width,
                viewportHeight = height,
                imageWidth = imageWidth,
                imageHeight = imageHeight,
                headerHeight = headerHeight,
                headerFooterWidth = labelsWidth,
                headerTop = imageTop,
                imageTop = imageTop,
                footerTop = imageTop + imageHeight - headerHeight,
                contentHeight = height,
                scrolls = false,
                imageLeft = imageLeft,
                headerFooterLeft = if (isRightPage) imageLeft + imageWidth + labelGap else outerMargin,
                labelsBeside = true,
            )
        }

        /** The share of a facing page's width its margin keeps at least for the header and footer. */
        const val MIN_LABEL_SHARE = 0.35f

        /**
         * How many times smaller than the line images the masks of a page [imageWidth] wide may be decoded
         * ([com.haithamassoli.aywabayan.ui.pack.stackLineMasks]): 2 while the page draws them at half their width
         * or less, so they are never stretched, else 1.
         */
        fun lineMaskSample(imageWidth: Int): Int = if (imageWidth * 2 <= LINE_IMAGE_WIDTH) 2 else 1

        /** Width of the pack's line images. */
        private const val LINE_IMAGE_WIDTH = 1440

        /** A label row beside a facing page, as a share of the page's width: about twice the row above a page. */
        private const val LABEL_ROW = 0.09f

        /** Between a facing page and its labels, as a share of the page's width. */
        private const val LABEL_GAP = 0.05f

        /** Above and below the lines of a facing page, as a share of the height: the lines nearly fill it. */
        private const val FACING_PAD = 0.015f

        /** The quarter's footer frame (1983 × 342) is at most this many label rows wide ([footerFrameHeight]). */
        private const val WIDEST_FOOTER = 1983f / 342f

        private fun headerFooterWidth(imageWidth: Int): Int = imageWidth - 2 * (imageWidth * 0.027f).toInt()
    }
}
