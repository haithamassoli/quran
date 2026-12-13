package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntRect
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.WordRef

/** What a long-press on the page landed on. */
@Immutable
internal sealed interface PageHit {
    /** The ayah to highlight while the sheet is open. */
    val ayah: AyahKey

    /** A word: opens the word study sheet. */
    data class Word(
        val word: WordRef,
    ) : PageHit {
        override val ayah: AyahKey get() = word.ayah
    }

    /** An ayah marker, or a part of an ayah that is not a word: opens the ayah actions sheet. */
    data class Ayah(
        override val ayah: AyahKey,
    ) : PageHit
}

/**
 * Finds what lies under ([x], [y]), given in px relative to the top-left corner of the image area.
 *
 * Rows are the integer-pitch highlight rows of [PageGeometry.rowTop], as in the Ayah app's own hit test, so a
 * press anywhere between two lines of text belongs to exactly one line. Markers are checked first (they are
 * drawn over the ayah area and are the natural target to press), then the word boxes, then the ayah segments.
 */
internal fun MushafPage.hitTest(
    geometry: PageGeometry,
    x: Float,
    y: Float,
    includeAyahGaps: Boolean = true,
): PageHit? {
    markers
        .firstOrNull { geometry.markerRect(it).contains(x, y) }
        ?.let { return PageHit.Ayah(it.ayah) }

    val line = geometry.lineAt(y) ?: return null
    val fraction = x / geometry.imageWidth
    lines
        .firstOrNull { it.number == line }
        ?.words
        ?.firstOrNull { fraction >= it.left && fraction <= it.right }
        ?.let { return PageHit.Word(it.word) }

    // A missed hint must never give away the entire ayah in memorization mode.
    if (!includeAyahGaps) return null
    return ayahs
        .firstOrNull { ayah -> ayah.segments.any { it.line == line && fraction >= it.left && fraction <= it.right } }
        ?.let { PageHit.Ayah(it.key) }
}

private fun IntRect.contains(
    x: Float,
    y: Float,
): Boolean = x >= left && x < right && y >= top && y < bottom
