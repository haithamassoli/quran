package io.github.haithamassoli44.quran.ui.study.panel

/**
 * What the reader picked in the study panel. A remembered tab that a word or ayah does not have is skipped for
 * that one (the first available tab shows instead) but kept for the next.
 */
internal data class StudyPanelChoices(
    val segment: StudySegment = StudySegment.WORD,
    val wordTab: WordTab? = null,
    val ayahTab: AyahTab? = null,
    /** The book of التفسير, a `tafsir_book` id. */
    val tafsirBook: Int? = null,
    val irabSource: IrabSource? = null,
    val surahTab: SurahTab? = null,
    val ayahCountBook: AyahCountBook? = null,
)
