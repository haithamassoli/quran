package com.haithamassoli.aywabayan.ui.study

import com.haithamassoli.aywabayan.ui.study.panel.StudyPanelChoices
import com.haithamassoli.aywabayan.ui.study.panel.StudyPanelViewModel
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirSectionKey
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirViewModel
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
