package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.PathSegment
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntRect
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.AyahSegment
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.ui.designsystem.FadingColors

/**
 * The rounded shapes behind the highlighted ayahs of one page, in the soft corners of Material 3 Expressive.
 *
 * Rounding every row of an ayah on its own would cut a notch between the lines of an ayah that runs over several
 * of them, and between two shaded ayahs of the same topic that meet on a line. So consecutive ayahs that show the
 * same colour are drawn as one outline: the union of their rows, whose corners, outer and inner, are then rounded
 * ([roundCorners]). An ayah of another colour, such as the selected one inside a shaded topic, keeps its own
 * outline. The rows still tile the page without gaps (see [PageGeometry.segmentRect]); only the corners change.
 *
 * The outlines depend on the page and its geometry only, so they are built and rounded once per run of ayahs and
 * kept: a frame of a fade or of a page swipe fills ready paths. The rounding is part of the path rather than a path
 * effect of the paint, which the renderer would apply again on every draw. Not thread-safe; used from the draw
 * pass only.
 */
internal class HighlightOutlines(
    private val page: MushafPage,
    private val geometry: PageGeometry,
) {
    private val outlines = HashMap<Int, Path>()
    private val radius = geometry.rowPitch * CORNER_FRACTION

    /** Draws the [highlights] of the page, each run of ayahs of one colour as one rounded shape. */
    fun DrawScope.draw(highlights: FadingColors<AyahKey>) {
        val ayahs = page.ayahs
        var index = 0
        while (index < ayahs.size) {
            val color = highlights[ayahs[index].key]
            if (color == null) {
                index++
                continue
            }
            var last = index
            while (last + 1 < ayahs.size && highlights[ayahs[last + 1].key] == color) last++
            drawPath(outline(index, last), color)
            index = last + 1
        }
    }

    private fun outline(
        first: Int,
        last: Int,
    ): Path =
        outlines.getOrPut(first shl RUN_KEY_SHIFT or last) {
            val segments = (first..last).flatMap { page.ayahs[it].segments }
            geometry
                .highlightRows(segments)
                .fold(Path()) { union, row ->
                    val next = Path().apply { addRect(row.toRect()) }
                    val joined = Path()
                    // Rectangles on whole pixels always join; should one not, it is still drawn, only unjoined.
                    if (joined.op(union, next, PathOperation.Union)) joined else union.apply { addPath(next) }
                }.roundCorners(radius)
        }

    private companion object {
        /**
         * The corner radius as a part of the row height: about 12 dp on a phone in portrait, a medium corner of the
         * theme. Rows are taller in landscape, and so are the corners.
         */
        const val CORNER_FRACTION = 0.25f

        /** A page has far fewer than 2^16 ayahs, so the first and the last index of a run fit in one key. */
        const val RUN_KEY_SHIFT = 16
    }
}

/**
 * The rows of [segments], with the segments of one line that touch or nearly touch joined into one. Segments of the
 * pack that meet come out touching or overlapping; the slack only keeps a run in one piece should the data leave a
 * hair's breadth between two ayahs.
 */
internal fun PageGeometry.highlightRows(segments: List<AyahSegment>): List<IntRect> =
    segments
        .map { segmentRect(it) }
        .groupBy { it.top }
        .values
        .flatMap { line ->
            line.sortedBy { it.left }.fold(mutableListOf<IntRect>()) { rows, rect ->
                val previous = rows.lastOrNull()
                if (previous != null && rect.left <= previous.right + JOIN_SLACK) {
                    rows[rows.lastIndex] = previous.copy(right = maxOf(previous.right, rect.right))
                } else {
                    rows += rect
                }
                rows
            }
        }

/**
 * This outline, made of straight lines, with every corner rounded by [radius], or by half the shorter of its two
 * sides when that is less, like Android's `CornerPathEffect` and Skia's `SkCornerPathEffect`: a quadratic curve
 * from a point on the side before the corner to a point on the side after it, with the corner as control point.
 */
internal fun Path.roundCorners(radius: Float): Path {
    val rounded = Path()
    val corners = mutableListOf<Offset>()

    fun closeContour() {
        if (corners.size > 2 && corners.first() == corners.last()) corners.removeAt(corners.lastIndex)
        if (corners.size > 2) rounded.addRoundedPolygon(corners, radius)
        corners.clear()
    }
    for (segment in iterator()) {
        val points = segment.points
        when (segment.type) {
            PathSegment.Type.Move -> {
                closeContour()
                corners += Offset(points[0], points[1])
            }

            // The union of rectangles has straight sides only; a curve would keep its end as a corner.
            PathSegment.Type.Line, PathSegment.Type.Quadratic, PathSegment.Type.Conic, PathSegment.Type.Cubic -> {
                val end = Offset(points[points.size - 2], points[points.size - 1])
                if (end != corners.lastOrNull()) corners += end
            }

            PathSegment.Type.Close -> {
                closeContour()
            }

            PathSegment.Type.Done -> {
                Unit
            }
        }
    }
    closeContour()
    return rounded
}

private fun Path.addRoundedPolygon(
    corners: List<Offset>,
    radius: Float,
) {
    roundedCorners(corners, radius).forEachIndexed { index, rounded ->
        if (index == 0) moveTo(rounded.entry.x, rounded.entry.y) else lineTo(rounded.entry.x, rounded.entry.y)
        quadraticTo(rounded.corner.x, rounded.corner.y, rounded.exit.x, rounded.exit.y)
    }
    close()
}

/** A rounded corner: the curve leaves the side before [corner] at [entry] and joins the side after it at [exit]. */
internal data class RoundedCorner(
    val entry: Offset,
    val corner: Offset,
    val exit: Offset,
)

/** The rounded corners of the closed polygon through [corners], in order. */
internal fun roundedCorners(
    corners: List<Offset>,
    radius: Float,
): List<RoundedCorner> =
    corners.mapIndexed { index, corner ->
        val before = corners[(index + corners.size - 1) % corners.size]
        val after = corners[(index + 1) % corners.size]
        RoundedCorner(corner.towards(before, radius), corner, corner.towards(after, radius))
    }

/** The point [radius] from this corner towards [other], but no further than halfway. */
private fun Offset.towards(
    other: Offset,
    radius: Float,
): Offset {
    val side = other - this
    val length = side.getDistance()
    return if (length == 0f) this else this + side * (minOf(radius, length / 2) / length)
}

private fun IntRect.toRect() = Rect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())

/** How far apart, in px, two segments of one line may be and still be joined. */
private const val JOIN_SLACK = 2
