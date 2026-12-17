package com.haithamassoli.aywabayan.ui.pack

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.haithamassoli.aywabayan.core.mushaf.Mushaf

/**
 * The 15 line masks of one page, stacked one under the other in a single alpha bitmap, [atlas].
 *
 * One bitmap rather than fifteen because every bitmap is a texture of its own, and creating a texture costs the
 * render thread about the same whatever its size: on a Galaxy S23, 0.7 to 0.9 ms for a line of 1440×232 as for one
 * of 720×116. A page turn that brought fifteen of them (thirty with two pages on screen) spent most of its frames
 * there; it now brings one a page.
 */
@Immutable
internal class PageLineMasks(
    val page: Int,
    val atlas: ImageBitmap?,
    private val sources: List<IntRect?>,
) {
    init {
        require(sources.size == Mushaf.LINES_PER_PAGE) { "A page has ${Mushaf.LINES_PER_PAGE} lines: ${sources.size}" }
    }

    /** Where 1-based [line] lies in [atlas], or `null` for an empty slot. */
    fun source(line: Int): IntRect? = sources[line - 1]
}

/** Draws 1-based [line] of [masks] into [dstOffset] and [dstSize], tinted by [colorFilter]; nothing for an empty slot. */
internal fun DrawScope.drawLineMask(
    masks: PageLineMasks,
    line: Int,
    dstOffset: IntOffset,
    dstSize: IntSize,
    colorFilter: ColorFilter?,
    alpha: Float = 1f,
) {
    val atlas = masks.atlas ?: return
    val source = masks.source(line) ?: return
    drawImage(
        image = atlas,
        srcOffset = source.topLeft,
        srcSize = source.size,
        dstOffset = dstOffset,
        dstSize = dstSize,
        alpha = alpha,
        colorFilter = colorFilter,
        filterQuality = FilterQuality.Low,
    )
}

/**
 * Stacks the decoded [lines] of [page] (an empty slot is `null`) into one [PageLineMasks], each [sample] times
 * smaller than its line image on each side (1 or 2), and lets the lines go.
 *
 * A [sample] of 2, for pages drawn at half the width of their images or less, keeps a quarter of the memory. Each
 * pixel of a halved line is the mean of its 2×2 block, as bilinear filtering gives at exactly half the size: skipping
 * every other pixel instead (Android's `inSampleSize`) would break the thin strokes of the script.
 *
 * [ATLAS_GAP] transparent rows part the lines, so that the filtering that draws one line never reaches the ink of
 * the next.
 */
internal fun stackLineMasks(
    page: Int,
    lines: List<ImageBitmap?>,
    sample: Int,
): PageLineMasks =
    try {
        var top = 0
        val placed = mutableListOf<Pair<ImageBitmap, IntRect>>()
        val sources =
            lines.map { line ->
                line?.let {
                    val height = it.height / sample
                    IntRect(0, top, it.width / sample, top + height).also { source ->
                        placed += line to source
                        top += height + ATLAS_GAP
                    }
                }
            }
        val width = placed.maxOfOrNull { (_, source) -> source.right } ?: 0
        val atlas = if (width == 0) null else drawLineAtlas(width, top - ATLAS_GAP, placed)
        PageLineMasks(page, atlas, sources)
    } finally {
        lines.forEach { it?.let(::releaseLineMask) }
    }

/** Transparent rows between two lines of an atlas: more than the filtering that draws a line reads past its edge. */
internal const val ATLAS_GAP = 2
