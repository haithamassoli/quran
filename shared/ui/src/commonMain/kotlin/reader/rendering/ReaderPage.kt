package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.runtime.Immutable
import com.haithamassoli.aywabayan.core.mushaf.MushafPage

/** A page ready to draw: the page data and its header text, which needs the surah names. */
@Immutable
internal data class ReaderPage(
    val page: MushafPage,
    /** The surah names of the header, joined with spaces, e.g. «الإخلاص الفلق الناس». */
    val surahNames: String,
)
