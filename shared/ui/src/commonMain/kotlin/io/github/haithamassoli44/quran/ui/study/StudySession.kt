package io.github.haithamassoli44.quran.ui.study

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Choices the reader made in the study screens, remembered for the rest of the process (not persisted): a reader
 * who switched to السعدي or to the i'rab tab keeps it for the next ayah or word instead of starting over.
 * A Koin singleton.
 */
internal class StudySession {
    /** The tafsir section picked last in [TafsirViewModel]. */
    val lastTafsirSection = MutableStateFlow<TafsirSectionKey?>(null)

    /** The segment and tabs picked last in [StudyPanelViewModel]. */
    val panelChoices = MutableStateFlow(StudyPanelChoices())
}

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
