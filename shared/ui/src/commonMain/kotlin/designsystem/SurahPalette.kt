// The palettes are artwork: each hex is a chosen colour, kept together so they can be compared.
@file:Suppress("MagicNumber")

package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The colours of a surah: its artwork in the system's media controls, the listening screen's backdrop and its play
 * button all come from one palette, as a music player takes its colours from an album's cover.
 *
 * Twelve calm palettes take turns by surah number, so neighbouring surahs differ and a surah always has the same
 * colours. Every palette is dark enough for [Pearl] text on [base] and [mid] (above 4.5:1, see the test) and its
 * [accent] is light enough to carry a [base]-coloured icon.
 *
 * @property base the darkest colour: the edges of the artwork and the floor of the backdrop.
 * @property mid the light behind the title of the artwork and the glow at the top of the backdrop.
 * @property accent the lines of the artwork, the play button and the part of the recitation already heard.
 */
@Immutable
internal data class SurahPalette(
    val base: Color,
    val mid: Color,
    val accent: Color,
)

internal fun surahPalette(surah: Int): SurahPalette = SurahPalettes[(surah - 1).mod(SurahPalettes.size)]

internal val SurahPalettes =
    listOf(
        // Turquoise, indigo, emerald, plum, amber, sea, rose, sage, slate, terracotta, violet, sand.
        SurahPalette(Color(0xFF0B2A2E), Color(0xFF1E6A6C), Color(0xFF7FD6C8)),
        SurahPalette(Color(0xFF121A3A), Color(0xFF2E3F80), Color(0xFFA9B8FF)),
        SurahPalette(Color(0xFF0D2A1E), Color(0xFF22603F), Color(0xFF8FE0B0)),
        SurahPalette(Color(0xFF2A1430), Color(0xFF5E2E68), Color(0xFFE3A8F0)),
        SurahPalette(Color(0xFF2E1C0E), Color(0xFF74491F), Color(0xFFFFC98A)),
        SurahPalette(Color(0xFF0B2236), Color(0xFF2A6A9C), Color(0xFF8CCBFF)),
        SurahPalette(Color(0xFF2E1218), Color(0xFF74303F), Color(0xFFFFB0BF)),
        SurahPalette(Color(0xFF1E2414), Color(0xFF4E5B30), Color(0xFFD2E39A)),
        SurahPalette(Color(0xFF161C24), Color(0xFF3A4A5A), Color(0xFFB9CBDB)),
        SurahPalette(Color(0xFF2E140E), Color(0xFF7A3A2C), Color(0xFFFFB49C)),
        SurahPalette(Color(0xFF1D1436), Color(0xFF46327E), Color(0xFFC6B4FF)),
        SurahPalette(Color(0xFF2A2212), Color(0xFF6E5A2A), Color(0xFFF0D08C)),
    )
