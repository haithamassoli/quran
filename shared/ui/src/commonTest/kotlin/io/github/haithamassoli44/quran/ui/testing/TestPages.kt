package io.github.haithamassoli44.quran.ui.testing

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.AyahMarker
import io.github.haithamassoli44.quran.core.mushaf.AyahSegment
import io.github.haithamassoli44.quran.core.mushaf.LineType
import io.github.haithamassoli44.quran.core.mushaf.MushafLine
import io.github.haithamassoli44.quran.core.mushaf.MushafPage
import io.github.haithamassoli44.quran.core.mushaf.PageAyah
import io.github.haithamassoli44.quran.core.mushaf.WordBox
import io.github.haithamassoli44.quran.core.mushaf.WordRef

/**
 * Line 3 of page 10 as the data pack has it: the end of 2:62 (words 18–24 and its marker) and the start of
 * 2:63 (words 1–2). The other lines are empty.
 */
internal fun page10Line3(number: Int = 10): MushafPage {
    val ayah62 = AyahKey(2, 62)
    val ayah63 = AyahKey(2, 63)
    val boxes =
        listOf(
            Triple(ayah62, 18, 0.860075f to 0.972222f),
            Triple(ayah62, 19, 0.798904f to 0.860075f),
            Triple(ayah62, 20, 0.696953f to 0.802611f),
            Triple(ayah62, 21, 0.562561f to 0.690464f),
            Triple(ayah62, 22, 0.503244f to 0.562561f),
            Triple(ayah62, 23, 0.433731f to 0.502317f),
            Triple(ayah62, 24, 0.285437f to 0.424463f),
            Triple(ayah63, 1, 0.151973f to 0.213145f),
            Triple(ayah63, 2, 0.027778f to 0.142705f),
        ).map { (ayah, word, span) -> WordBox(WordRef(ayah, word), span.first, span.second) }
    return MushafPage(
        number = number,
        juz = 1,
        juzTitle = "الجزء الأول",
        headerSurahs = listOf(2),
        startingQuarter = null,
        lines =
            (1..15).map { line ->
                MushafLine(line, LineType.TEXT, isEmpty = false, words = if (line == 3) boxes else emptyList())
            },
        ayahs =
            listOf(
                PageAyah(ayah62, section = 21, segments = listOf(AyahSegment(line = 3, left = 0.221409f, right = 1f))),
                PageAyah(ayah63, section = 22, segments = listOf(AyahSegment(line = 3, left = 0f, right = 0.221409f))),
            ),
        markers = listOf(AyahMarker(ayah62, line = 3, centerX = 0.248909f, centerY = 0.496732f)),
        surahHeaders = emptyList(),
    )
}
