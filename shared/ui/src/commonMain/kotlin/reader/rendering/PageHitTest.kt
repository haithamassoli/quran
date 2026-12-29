package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntRect
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.AyahMarker
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.WordRef

/** Neighbouring ayahs of one surah highlighted together: from [first] to its ayah [last], the same for one ayah. */
@Immutable
internal data class AyahSpan(
    val first: AyahKey,
    val last: Int = first.ayah,
) {
    operator fun contains(ayah: AyahKey): Boolean = ayah.surah == first.surah && ayah.ayah in first.ayah..last
}

/**
 * What a page tints: the [selected] ayahs, and more lightly the ones a recitation repeats around the ayah heard. An ayah
 * the reader has just [opened] here is also brought into view.
 */
@Immutable
internal data class TintedAyahs(
    val selected: AyahSpan?,
    val repeated: ClosedRange<AyahKey>?,
    val opened: OpenedAyah? = null,
)

/** An [ayah] a search result or a link opened: scrolled to once, and not again when the reader comes back to its page. */
internal class OpenedAyah(
    val ayah: AyahKey,
) {
    var shown = false
}

/** What a long-press on the page landed on, or a tap on an ayah number ([markerTapAt]). */
@Immutable
internal sealed interface PageHit {
    /** The ayah to highlight while the sheet is open. */
    val ayah: AyahKey

    /** What to highlight: [ayah], and the ones after it when a link points at several. */
    val span: AyahSpan get() = AyahSpan(ayah)

    /** A word: opens the word study sheet. */
    data class Word(
        val word: WordRef,
    ) : PageHit {
        override val ayah: AyahKey get() = word.ayah
    }

    /** An ayah marker, or a part of an ayah that is not a word: opens the ayah actions sheet. */
    data class Ayah(
        override val ayah: AyahKey,
        /** The last ayah of the ones a link points at, which only the highlight follows. */
        val last: Int = ayah.ayah,
    ) : PageHit {
        override val span: AyahSpan get() = AyahSpan(ayah, last)
    }
}

/**
 * Finds what lies under ([x], [y]), given in px relative to the top-left corner of the image area.
 *
 * Rows are the integer-pitch highlight rows of [PageGeometry.rowTop], as in the Ayah app's own hit test, so a
 * press anywhere between two lines of text belongs to exactly one line. Markers are checked first (they are
 * drawn over the ayah area and are the natural target to press), then the word boxes, then the ayah segments.
 *
 * @param numberShown an exercise may hide the markers of its hidden ayahs; one that is not drawn takes no touch, or a
 *   tap meant for a word beside it would show the whole ayah.
 */
internal fun MushafPage.hitTest(
    geometry: PageGeometry,
    x: Float,
    y: Float,
    includeAyahGaps: Boolean = true,
    numberShown: (AyahKey) -> Boolean = { true },
): PageHit? {
    markers
        .firstOrNull { geometry.markerRect(it).contains(x, y) && numberShown(it.ayah) }
        ?.let { return PageHit.Ayah(it.ayah) }

    wordAt(geometry, x, y)?.let { return PageHit.Word(it) }

    val line = geometry.lineAt(y) ?: return null
    val fraction = x / geometry.imageWidth
    // A missed hint must never give away the entire ayah in memorization mode.
    if (!includeAyahGaps) return null
    return ayahs
        .firstOrNull { ayah -> ayah.segments.any { it.line == line && fraction >= it.left && fraction <= it.right } }
        ?.let { PageHit.Ayah(it.key) }
}

/**
 * The ayah whose number a tap at ([x], [y]) meant, in px relative to the top-left corner of the image area, or `null`
 * when the tap was not for a number and toggles the bars as before.
 *
 * The drawn frame is small, so each marker also takes the free space around it, up to [touchSize] px across
 * ([PageGeometry.markerTouchRect]). Words always win over that space: a tap on the frame itself opens the ayah, a
 * tap on a word box does not, and only then does the space around the frames count, the nearest marker where two
 * of them reach the same point. The practice mode keeps [hitTest], which never takes a tap for a number.
 */
internal fun MushafPage.markerTapAt(
    geometry: PageGeometry,
    x: Float,
    y: Float,
    touchSize: Int,
): AyahKey? {
    val drawn = markers.firstOrNull { geometry.markerRect(it).contains(x, y) }
    return when {
        drawn != null -> {
            drawn.ayah
        }

        wordAt(geometry, x, y) != null -> {
            null
        }

        else -> {
            markers
                .filter { geometry.markerTouchRect(it, touchSize).contains(x, y) }
                .minByOrNull { geometry.distanceToMarker(it, x, y) }
                ?.ayah
        }
    }
}

/**
 * The ayah a handle dragged to ([x], [y]) stands in, in px relative to the top-left corner of the image area: the one
 * there, or beside the text (a margin, a surah's title, off the page) the nearest on the nearest line that has one.
 */
internal fun MushafPage.ayahNear(
    geometry: PageGeometry,
    x: Float,
    y: Float,
): AyahKey? =
    ayahs
        .flatMap { ayah -> ayah.segments.map { ayah.key to geometry.segmentRect(it) } }
        .minWithOrNull(
            compareBy(
                { (_, row) -> maxOf(row.top - y, y - (row.bottom - 1), 0f) },
                { (_, row) -> maxOf(row.left - x, x - (row.right - 1), 0f) },
            ),
        )?.first

private fun MushafPage.wordAt(
    geometry: PageGeometry,
    x: Float,
    y: Float,
): WordRef? {
    val line = geometry.lineAt(y) ?: return null
    val fraction = x / geometry.imageWidth
    return lines
        .firstOrNull { it.number == line }
        ?.words
        ?.firstOrNull { fraction >= it.left && fraction <= it.right }
        ?.word
}

/** Squared distance from ([x], [y]) to the centre of the frame of [marker]. */
private fun PageGeometry.distanceToMarker(
    marker: AyahMarker,
    x: Float,
    y: Float,
): Float {
    val frame = markerRect(marker)
    val dx = x - (frame.left + frame.right) / 2f
    val dy = y - (frame.top + frame.bottom) / 2f
    return dx * dx + dy * dy
}

internal fun IntRect.contains(
    x: Float,
    y: Float,
): Boolean = x >= left && x < right && y >= top && y < bottom
