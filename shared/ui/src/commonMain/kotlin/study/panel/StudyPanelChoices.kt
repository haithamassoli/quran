package com.haithamassoli.aywabayan.ui.study.panel

/**
 * The tabs the reader picked in the study panel, remembered for the next panel. A remembered tab that a word or ayah
 * does not have is skipped for that one (the first available tab shows instead) but kept for the next.
 *
 * The segment is not among them: a long press on a word asks about that word, so every panel opens on الكلمة,
 * whichever segment the previous one was closed on ([StudyPanelViewModel] keeps it while the panel is open).
 */
internal data class StudyPanelChoices(
    val wordTab: WordTab? = null,
    val ayahTab: AyahTab? = null,
    /** The book of التفسير: a `tafsir_book` id, or the negative one of a downloaded book. */
    val tafsirBook: Int? = null,
    val irabSource: IrabSource? = null,
    val surahTab: SurahTab? = null,
    val ayahCountBook: AyahCountBook? = null,
)
