package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntRect
import kotlin.math.floor

/**
 * Where a drawn page names a surah, in the page's content: the ornamental frame its title stands in ([banner]), or its
 * name in the header.
 */
@Immutable
internal data class SurahPlace(
    val surah: Int,
    val frame: IntRect,
    val banner: Boolean,
)

/** The names of this page's header, then its banners, as they are read. [names] is the header text as measured. */
internal fun ReaderPage.surahPlaces(
    geometry: PageGeometry,
    names: PlacedText?,
): List<SurahPlace> {
    val inHeader = names?.let { namePlaces(geometry, it) }.orEmpty()
    val banners =
        page.surahHeaders.map {
            val frame = geometry.chapterFrameRect(it).translate(geometry.imageLeft, geometry.imageTop)
            SurahPlace(it.surah, frame, banner = true)
        }
    return inHeader + banners
}

/** Each name on its own, though the header is one text: a page of three short surahs names all three. */
private fun ReaderPage.namePlaces(
    geometry: PageGeometry,
    names: PlacedText,
): List<SurahPlace> {
    val left = geometry.headerFooterLeft + names.topLeft.x
    val top = geometry.headerTop + names.topLeft.y
    var start = 0
    return surahs.filter { it.name.isNotEmpty() }.map { (surah, name) ->
        val letters = (start until start + name.length).map(names.layout::getBoundingBox)
        start += name.length + 1
        val frame =
            IntRect(
                left = floor(left + letters.minOf { it.left }).toInt(),
                top = floor(top).toInt(),
                right = floor(left + letters.maxOf { it.right }).toInt(),
                bottom = floor(top + names.layout.size.height).toInt(),
            )
        SurahPlace(surah, frame, banner = false)
    }
}

/**
 * The surah a press at ([x], [y]) is for, given its [places] in the same coordinates (the page's content), or `null`
 * when it is for something else.
 *
 * A banner is lower than a finger on most phones, and a name in the header lower still, so each also takes the free
 * room around it, up to [touchSize] px each way. The text of the ayahs wins over that room: a press on the first line
 * of a page is for its word, not for the name above it. The frame of a banner reaches into the lines beside it too:
 * there the words and the numbers win, and only the space between them is the banner's.
 */
internal fun ReaderPage.surahAt(
    places: List<SurahPlace>,
    geometry: PageGeometry,
    x: Float,
    y: Float,
    touchSize: Int,
): Int? {
    fun onText(gaps: Boolean) =
        page.hitTest(geometry, x - geometry.imageLeft, y - geometry.imageTop, includeAyahGaps = gaps) != null
    if (onText(gaps = false)) return null
    val place =
        places.firstOrNull { it.banner && it.frame.contains(x, y) }
            ?: places
                .filter { !onText(gaps = true) && it.frame.grownTo(touchSize).contains(x, y) }
                .minByOrNull { it.frame.distanceTo(x, y) }
    return place?.surah
}

private fun IntRect.grownTo(size: Int): IntRect {
    val sides = maxOf(size - width, 0) / 2
    val ends = maxOf(size - height, 0) / 2
    return IntRect(left - sides, top - ends, right + sides, bottom + ends)
}

/** Squared, and 0 inside. */
private fun IntRect.distanceTo(
    x: Float,
    y: Float,
): Float {
    val dx = maxOf(left - x, x - right, 0f)
    val dy = maxOf(top - y, y - bottom, 0f)
    return dx * dx + dy * dy
}
