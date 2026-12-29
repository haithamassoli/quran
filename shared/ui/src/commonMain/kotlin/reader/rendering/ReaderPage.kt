package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.runtime.Immutable
import com.haithamassoli.aywabayan.core.mushaf.MushafPage

/** A surah named in the header of a page. */
@Immutable
internal data class HeaderSurah(
    val number: Int,
    val name: String,
)

/** A page ready to draw: the page data and the names of its header, which only the surah index knows. */
@Immutable
internal data class ReaderPage(
    val page: MushafPage,
    val surahs: List<HeaderSurah>,
) {
    /** The surah names of the header, joined with spaces, e.g. «الإخلاص الفلق الناس». */
    val surahNames: String = surahs.joinToString(" ") { it.name }
}
