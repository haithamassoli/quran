package com.haithamassoli.aywabayan.ui.study

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.data.pack.DataPack
import com.haithamassoli.aywabayan.data.pack.DataPackState
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * What the card of a surah adds to its name and its count of ayahs, which the app knows without the pack. Each is
 * `null` when the pack could not tell it, and the card then leaves it out.
 */
internal data class SurahInfoUiState(
    /** The glyph of the titles' font that spells «سورة <name>». */
    val titleCodePoint: Int?,
    val startPage: Int?,
    val revelationOrder: Int?,
    val goal: String?,
)

/** State of [SurahInfoSheet]; `null` until read, so that the sheet opens at the height it keeps. */
internal class SurahInfoViewModel(
    surah: Int,
    studyRepository: StudyRepository,
    mushafRepository: MushafRepository,
    pack: DataPack,
    logger: Logger,
) : ViewModel() {
    private val shown = MutableStateFlow<SurahInfoUiState?>(null)
    val state: StateFlow<SurahInfoUiState?> = shown.asStateFlow()

    init {
        val log = logger.withTag("SurahInfo")
        viewModelScope.launch {
            val study = async { log.loadOrNull("study of surah $surah") { studyRepository.surah(surah) } }
            val entry = log.loadOrNull("surah $surah") { mushafRepository.surahs().firstOrNull { it.number == surah } }
            val known = SurahInfoUiState(entry?.titleCodePoint, entry?.startPage, revelationOrder = null, goal = null)
            // While that database is copied, or when it could not be, the card opens without it and is completed later.
            if (pack.study.value != DataPackState.Ready) shown.value = known
            val read = study.await()
            shown.value =
                known.copy(
                    revelationOrder = read?.statistics?.revelationOrder,
                    goal = read?.goals?.takeIf { it.isNotBlank() },
                )
        }
    }
}
