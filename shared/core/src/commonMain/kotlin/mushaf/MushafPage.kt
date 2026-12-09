package io.github.haithamassoli44.quran.core.mushaf

import io.github.haithamassoli44.quran.core.AyahKey

/**
 * Everything needed to draw one mushaf page and to hit-test taps on it.
 *
 * Coordinates follow one convention everywhere:
 * - [MushafLine.number] and every `line` field are 1-based, `1..Mushaf.LINES_PER_PAGE`.
 * - Horizontal positions are fractions of the full line-image width, `0.0` = left edge, `1.0` = right edge.
 * - Vertical centres are fractions of the line-image height.
 */
data class MushafPage(
    val number: Int,
    /** Juz named in the header, `1..30`. */
    val juz: Int,
    /** Arabic juz title for the header, e.g. `الجزء الأول`. */
    val juzTitle: String,
    /** Surahs named in the header (usually one; two when a surah starts mid-page). */
    val headerSurahs: List<Int>,
    /** The hizb quarter that starts on this page, shown in the footer frame; `null` on most pages. */
    val startingQuarter: QuarterStart?,
    /** The 15 line slots, ordered top to bottom. */
    val lines: List<MushafLine>,
    /** Ayahs that have at least one segment on this page, in reading order. */
    val ayahs: List<PageAyah>,
    /** End-of-ayah markers on this page. */
    val markers: List<AyahMarker>,
    /** Ornamental frames under surah title lines on this page. */
    val surahHeaders: List<SurahHeaderFrame>,
) {
    /** Right-hand page (odd number); the footer frame sits on the outer edge. */
    val isRight: Boolean get() = Mushaf.isRightPage(number)
}

data class QuarterStart(
    /** `1..240`. */
    val quarter: Int,
    /** Arabic title, e.g. `١/٤ الحزب ١`. */
    val title: String,
)

enum class LineType { SURAH_HEADER, BASMALA, TEXT }

data class MushafLine(
    /** `1..15`. */
    val number: Int,
    val type: LineType,
    /** No image exists for an empty slot (only on pages 1 and 2). */
    val isEmpty: Boolean,
    /** Tap boxes of the words on this line, right to left. */
    val words: List<WordBox>,
)

data class WordBox(
    val word: WordRef,
    val left: Float,
    val right: Float,
)

/** One ayah's presence on a page. */
data class PageAyah(
    val key: AyahKey,
    /** Topic section id; the ayah is shaded when [isShadedSection] (and the reader enabled sections). */
    val section: Int,
    /** One rectangle per line the ayah occupies on this page. */
    val segments: List<AyahSegment>,
) {
    val isShadedSection: Boolean get() = section % 2 == 0
}

data class AyahSegment(
    val line: Int,
    val left: Float,
    val right: Float,
)

data class AyahMarker(
    val ayah: AyahKey,
    val line: Int,
    val centerX: Float,
    val centerY: Float,
)

data class SurahHeaderFrame(
    val surah: Int,
    val line: Int,
    val centerY: Float,
)
