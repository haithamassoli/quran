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

    /** The word tab picked last in [WordStudyViewModel]. */
    val lastWordTab = MutableStateFlow<WordTab?>(null)
}
